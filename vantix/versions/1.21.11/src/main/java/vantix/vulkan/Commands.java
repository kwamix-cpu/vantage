package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuFence;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferCopy;
import org.lwjgl.vulkan.VkBufferImageCopy;
import org.lwjgl.vulkan.VkClearAttachment;
import org.lwjgl.vulkan.VkClearColorValue;
import org.lwjgl.vulkan.VkClearDepthStencilValue;
import org.lwjgl.vulkan.VkClearRect;
import org.lwjgl.vulkan.VkClearValue;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkImageBlit;
import org.lwjgl.vulkan.VkImageCopy;
import org.lwjgl.vulkan.VkImageMemoryBarrier;
import org.lwjgl.vulkan.VkImageSubresourceRange;
import org.lwjgl.vulkan.VkRenderPassBeginInfo;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;

/**
 * Writes down what the graphics card has to do. Drawing to the same picture goes on where it left off, and filling one
 * with a color waits until something is drawn to it, because the card does both together for free.
 */
final class Commands implements CommandEncoder {
    private static final int TRANSFER = VK10.VK_PIPELINE_STAGE_TRANSFER_BIT, ALL = VK10.VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,
            READ = VK10.VK_ACCESS_TRANSFER_READ_BIT, WRITE = VK10.VK_ACCESS_TRANSFER_WRITE_BIT;

    private final Gpu gpu;
    final Work work;
    final Draws draws;
    private final Targets targets;
    private @Nullable Pass pass;
    /** What's drawn to, and whether the card has been told. */
    View color;
    @Nullable View depth;
    boolean open;
    /** To be filled when drawing starts, because the game said so when it started to draw. */
    private boolean newColor, newDepth;
    private int fillColor;
    private double fillDepth;
    /** Something was copied that later commands may read. */
    private boolean copied;
    /** Textures with data on the way in the first part of the load. */
    private final List<Texture> early = new ArrayList<>();
    private @Nullable Timer timer;

    Commands(Gpu gpu, Work work, Targets targets) {
        this.gpu = gpu;
        this.work = work;
        this.targets = targets;
        draws = new Draws(gpu, this, work);
    }

    // drawing

    @Override public RenderPass createRenderPass(Supplier<String> label, GpuTextureView color, OptionalInt fill) { return createRenderPass(label, color, fill, null, OptionalDouble.empty()); }

    @Override
    public RenderPass createRenderPass(Supplier<String> label, GpuTextureView to, OptionalInt fill, @Nullable GpuTextureView far, OptionalDouble fillFar) {
        outside();
        if (to.isClosed() || far != null && far.isClosed()) throw new IllegalStateException((to.isClosed() ? "Color" : "Depth") + " texture is closed");
        drawable(to.texture());
        if (far != null) drawable(far.texture());
        View c = (View) to, d = (View) far;
        gpu.gl.passing();
        return draw(c, fill, d, fillFar);
    }

    /** Starts to draw to these. */
    Pass draw(View c, OptionalInt fill, @Nullable View d, OptionalDouble fillFar) {
        if (c != color || d != depth) {
            stop();
            color = c;
            depth = d;
        }
        if (fill.isPresent()) {
            newColor = true;
            fillColor = fill.getAsInt();
            if (color.of.getMipLevels() == 1) color.of.clear = false;
        }
        if (d != null && fillFar.isPresent()) {
            newDepth = true;
            fillDepth = fillFar.getAsDouble();
            if (depth.of.getMipLevels() == 1) depth.of.clear = false;
        }
        if (open && (newColor || newDepth)) fill(0, 0, Targets.width(color, depth), Targets.height(color, depth));
        draws.start(Targets.width(c, d), Targets.height(c, d));
        return pass = new Pass(this, draws);
    }

    private static void drawable(GpuTexture t) {
        if ((t.usage() & GpuTexture.USAGE_RENDER_ATTACHMENT) == 0) throw new IllegalStateException("Texture " + t.getLabel() + " must have USAGE_RENDER_ATTACHMENT");
        if (t.getDepthOrLayers() > 1) throw new UnsupportedOperationException("Textures with multiple depths or layers are not yet supported as an attachment");
    }

    private void outside() { if (pass != null) throw new IllegalStateException("Close the existing render pass before performing additional commands"); }

    /** Whether the game draws to something right now, so that little else can be done. */
    boolean busy() { return pass != null; }

    /** The game is done drawing to this for now. */
    void end() {
        pass = null;
        keep();
    }

    /** Filling that nothing was drawn after stays for later. */
    private void keep() {
        if (newColor) {
            if (color.of.getMipLevels() > 1) begin();
            else {
                color.of.clear = true;
                color.of.clearColor = fillColor;
            }
        }
        if (newDepth) {
            if (depth.of.getMipLevels() > 1) begin();
            else {
                depth.of.clear = true;
                depth.of.clearDepth = fillDepth;
            }
        }
        newColor = newDepth = false;
    }

    /** Tells the card what's drawn to, if it hasn't been told. */
    void begin() {
        if (open) return;
        Texture c = color.of, d = depth == null ? null : depth.of;
        if (c.clear && !newColor && c.getMipLevels() == 1) {
            newColor = true;
            fillColor = c.clearColor;
            c.clear = false;
        }
        if (d != null && d.clear && !newDepth && d.getMipLevels() == 1) {
            newDepth = true;
            fillDepth = d.clearDepth;
            d.clear = false;
        }
        settle();
        turn(c, c.drawn(), newColor && c.getMipLevels() == 1);
        if (d != null) turn(d, d.drawn(), newDepth && d.getMipLevels() == 1);
        if (c.both || d != null && d.both) Work.barrier(work.main(), ALL, VK10.VK_ACCESS_MEMORY_WRITE_BIT, ALL, VK10.VK_ACCESS_MEMORY_READ_BIT | VK10.VK_ACCESS_MEMORY_WRITE_BIT);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkRenderPassBeginInfo info = VkRenderPassBeginInfo.calloc(stack).sType$Default().renderPass(targets.way(color, depth, newColor, newDepth)).framebuffer(targets.pair(color, depth));
            info.renderArea().extent().set(Targets.width(color, depth), Targets.height(color, depth));
            VkClearValue.Buffer fill = VkClearValue.calloc(2, stack);
            if (newColor) color(fill.get(0).color(), fillColor);
            if (newDepth) fill.get(1).depthStencil().depth((float) fillDepth);
            info.pClearValues(fill);
            VK10.vkCmdBeginRenderPass(work.main(), info, VK10.VK_SUBPASS_CONTENTS_INLINE);
        }
        open = true;
        newColor = newDepth = false;
    }

    /** Has to be called before anything that can't be done while drawing. */
    void stop() {
        if (!open) return;
        VK10.vkCmdEndRenderPass(work.main());
        open = false;
    }

    private static void color(VkClearColorValue to, int argb) {
        to.float32(0, (argb >> 16 & 255) / 255F).float32(1, (argb >> 8 & 255) / 255F).float32(2, (argb & 255) / 255F).float32(3, (argb >>> 24) / 255F);
    }

    /** Fills a part of what's drawn to right now. */
    private void fill(int x, int y, int width, int height) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkClearAttachment.Buffer what = VkClearAttachment.calloc((newColor ? 1 : 0) + (newDepth ? 1 : 0), stack);
            int i = 0;
            if (newColor) color(what.get(i++).aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT).colorAttachment(0).clearValue().color(), fillColor);
            if (newDepth) what.get(i).aspectMask(VK10.VK_IMAGE_ASPECT_DEPTH_BIT).clearValue().depthStencil().depth((float) fillDepth);
            VkClearRect.Buffer where = VkClearRect.calloc(1, stack).layerCount(1);
            where.rect().offset().set(x, y);
            where.rect().extent().set(width, height);
            VK10.vkCmdClearAttachments(work.main(), what, where);
        }
        newColor = newDepth = false;
    }

    // filling

    private void fillable(GpuTexture t, boolean far) {
        if (far ? !t.getFormat().hasDepthAspect() : !t.getFormat().hasColorAspect()) throw new IllegalStateException("Trying to clear a " + (far ? "non-depth texture as depth" : "non-color texture as color"));
        if (t.isClosed()) throw new IllegalStateException((far ? "Depth" : "Color") + " texture is closed");
        drawable(t);
    }

    @Override public void clearColorTexture(GpuTexture texture, int argb) {
        outside();
        fillable(texture, false);
        Texture t = gpu.real(texture);
        // while it's drawn to, the others may already hold something from before
        if (color != null && color.of == t) stop();
        t.clear = true;
        t.clearColor = argb;
    }

    @Override public void clearDepthTexture(GpuTexture texture, double far) {
        outside();
        fillable(texture, true);
        Texture t = gpu.real(texture);
        if (depth != null && depth.of == t) stop();
        t.clear = true;
        t.clearDepth = far;
    }

    @Override public void clearColorAndDepthTextures(GpuTexture color, int argb, GpuTexture depth, double far) {
        clearColorTexture(color, argb);
        clearDepthTexture(depth, far);
    }

    @Override public void clearColorAndDepthTextures(GpuTexture colors, int argb, GpuTexture depths, double far, int x, int y, int width, int height) {
        outside();
        fillable(colors, false);
        fillable(depths, true);
        int w = colors.getWidth(0), h = colors.getHeight(0);
        if (x < 0 || y < 0 || width <= 0 || height <= 0 || x + width > w || y + height > h)
            throw new IllegalArgumentException("Region " + x + ", " + y + " of " + width + "x" + height + " isn't inside of the texture of " + w + "x" + h);
        Texture c = gpu.real(colors), d = gpu.real(depths);
        if (color == null || depth == null || color.of != c || depth.of != d || color.isClosed() || depth.isClosed()) {
            stop();
            color = gpu.whole(c);
            depth = gpu.whole(d);
        }
        begin();
        newColor = newDepth = true;
        fillColor = argb;
        fillDepth = far;
        fill(x, y, width, height);
    }

    /** Fills a part of these. */
    void fill(View c, @Nullable View d, boolean colors, boolean depths, int argb, double far, int x, int y, int width, int height) {
        boolean all = x <= 0 && y <= 0 && x + width >= Targets.width(c, d) && y + height >= Targets.height(c, d);
        if (all && c.of.getMipLevels() == 1 && (d == null || d.of.getMipLevels() == 1)) {
            if (colors) clearColorTexture(c.of, argb);
            if (depths) clearDepthTexture(d.of, far);
            return;
        }
        int left = Math.max(x, 0), bottom = Math.max(y, 0), right = Math.min(x + width, Targets.width(c, d)), top = Math.min(y + height, Targets.height(c, d));
        if (right <= left || top <= bottom) return;
        if (c != color || d != depth) {
            stop();
            color = c;
            depth = d;
        }
        begin();
        newColor = colors;
        newDepth = depths;
        fillColor = argb;
        fillDepth = far;
        fill(left, bottom, right - left, top - bottom);
    }

    /** Fills it now, because it's needed for something other than drawing to it. */
    private void fillNow(Texture t) {
        if (!t.clear) return;
        t.clear = false;
        VkCommandBuffer to;
        if (t.used != work.now) {
            early(t);
            to = work.first();
        } else {
            turn(t, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, true);
            to = work.main();
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageSubresourceRange all = VkImageSubresourceRange.calloc(stack).set(t.aspect(), 0, t.sizes, 0, t.getDepthOrLayers());
            if (t.depth()) {
                VK10.vkCmdClearDepthStencilImage(to, t.handle, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, VkClearDepthStencilValue.calloc(stack).depth((float) t.clearDepth), all);
            } else {
                VkClearColorValue value = VkClearColorValue.calloc(stack);
                color(value, t.clearColor);
                VK10.vkCmdClearColorImage(to, t.handle, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, value, all);
            }
        }
    }

    // getting textures ready

    private static int stages(int layout) {
        return switch (layout) {
            case VK10.VK_IMAGE_LAYOUT_UNDEFINED -> VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT;
            case VK10.VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL -> VK10.VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT;
            case VK10.VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL -> VK10.VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT | VK10.VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT;
            case VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL -> VK10.VK_PIPELINE_STAGE_VERTEX_SHADER_BIT | VK10.VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT;
            case VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL -> TRANSFER;
            default -> ALL;
        };
    }

    private static int uses(int layout) {
        return switch (layout) {
            case VK10.VK_IMAGE_LAYOUT_UNDEFINED -> 0;
            case VK10.VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL -> VK10.VK_ACCESS_COLOR_ATTACHMENT_READ_BIT | VK10.VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT;
            case VK10.VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL -> VK10.VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT | VK10.VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT;
            case VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL -> VK10.VK_ACCESS_SHADER_READ_BIT;
            case VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL -> READ;
            case VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL -> WRITE;
            default -> VK10.VK_ACCESS_MEMORY_READ_BIT | VK10.VK_ACCESS_MEMORY_WRITE_BIT;
        };
    }

    /** Changes how it's laid out, after everything that used it as it was. What's in it is lost when it's fresh. */
    static void change(VkCommandBuffer commands, long image, int aspect, int from, int to, int stagesFrom, int usesFrom, int stagesTo, int usesTo) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageMemoryBarrier.Buffer b = VkImageMemoryBarrier.calloc(1, stack).sType$Default().image(image).oldLayout(from).newLayout(to).srcAccessMask(usesFrom).dstAccessMask(usesTo)
                    .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED);
            b.subresourceRange().set(aspect, 0, VK10.VK_REMAINING_MIP_LEVELS, 0, VK10.VK_REMAINING_ARRAY_LAYERS);
            VK10.vkCmdPipelineBarrier(commands, stagesFrom, stagesTo, 0, null, null, b);
        }
    }

    private void turn(Texture t, int layout, boolean fresh) {
        if (!fresh) fillNow(t);
        t.used = work.now;
        if (t.layout == layout && layout != VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL) return;
        stop();
        change(work.main(), t.handle, t.aspect(), fresh ? VK10.VK_IMAGE_LAYOUT_UNDEFINED : t.layout, layout, stages(t.layout), uses(t.layout), stages(layout), uses(layout));
        t.layout = layout;
    }

    /** So that a shader can read it. Something that's drawn to at the same time has to be laid out for both. */
    void see(Texture t) {
        if (!t.both && (t == color.of || depth != null && t == depth.of)) {
            stop();
            t.both = true;
        }
        if (t.both && !open && t.layout == VK10.VK_IMAGE_LAYOUT_GENERAL)
            Work.barrier(work.main(), ALL, VK10.VK_ACCESS_MEMORY_WRITE_BIT, ALL, VK10.VK_ACCESS_MEMORY_READ_BIT | VK10.VK_ACCESS_MEMORY_WRITE_BIT);
        turn(t, t.seen(), false);
    }

    /** Gets it ready for data in the first part of the load. */
    private void early(Texture t) {
        VkCommandBuffer first = work.first();
        int to = VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL;
        if (t.early) {
            change(first, t.handle, t.aspect(), to, to, TRANSFER, WRITE, TRANSFER, WRITE);
            return;
        }
        change(first, t.handle, t.aspect(), t.layout, to, TRANSFER, WRITE, TRANSFER, WRITE);
        t.early = true;
        early.add(t);
        t.layout = t.earlyTo = (t.usage() & GpuTexture.USAGE_TEXTURE_BINDING) != 0 ? t.seen() : VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL;
    }

    /** Lets what follows see what was copied. */
    void settle() {
        if (!copied) return;
        stop();
        copied = false;
        Work.barrier(work.main(), TRANSFER, WRITE, ALL, VK10.VK_ACCESS_MEMORY_READ_BIT | VK10.VK_ACCESS_MEMORY_WRITE_BIT);
    }

    /** Before something is copied into or out of a buffer that commands before this may use. */
    private void copying() {
        stop();
        if (copied) Work.barrier(work.main(), TRANSFER, WRITE, TRANSFER, READ | WRITE);
        else Work.barrier(work.main(), ALL, VK10.VK_ACCESS_MEMORY_WRITE_BIT, TRANSFER, READ | WRITE);
        copied = true;
    }

    // buffers

    @Override public void writeToBuffer(GpuBufferSlice to, ByteBuffer data) {
        outside();
        Buffer b = open(to.buffer());
        needs(b, GpuBuffer.USAGE_COPY_DST, "USAGE_COPY_DST to be a destination for a copy");
        int size = data.remaining();
        if (size > to.length()) throw new IllegalArgumentException("Cannot write more data than the slice allows (attempting to write " + size + " bytes into a slice of length " + to.length() + ")");
        inside(to, b);
        write(b, to.offset(), data);
    }

    void write(Buffer b, long at, ByteBuffer data) {
        int size = data.remaining();
        if (size == 0) return;
        if (b.idle()) {
            MemoryUtil.memCopy(MemoryUtil.memAddress(data), b.at + at, size);
            return;
        }
        MemoryUtil.memCopy(MemoryUtil.memAddress(data), work.room(size), size);
        copy(work.roomBuffer, work.roomAt, b, at, size);
        plenty();
    }

    /** From memory that nothing else writes to. */
    private void copy(long from, long fromAt, Buffer b, long at, long size) {
        VkCommandBuffer to;
        if (b.used != work.now) {
            to = work.first();
            if (b.written == work.now) Work.barrier(to, TRANSFER, WRITE, TRANSFER, WRITE);
        } else {
            copying();
            to = work.main();
        }
        b.written = work.now;
        copy(to, from, fromAt, b.place, at, size);
    }

    private static void copy(VkCommandBuffer to, long from, long fromAt, long b, long at, long size) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VK10.vkCmdCopyBuffer(to, from, b, VkBufferCopy.calloc(1, stack).srcOffset(fromAt).dstOffset(at).size(size));
        }
    }

    /** So much data was sent that the card may start on it. */
    private void plenty() { if (work.sent > Work.PLENTY && pass == null) give(); }

    private static Buffer open(GpuBuffer b) {
        if (b.isClosed()) throw new IllegalStateException("Buffer already closed");
        return (Buffer) b;
    }

    private static void needs(GpuBuffer b, int usage, String what) { if ((b.usage() & usage) == 0) throw new IllegalStateException("Buffer needs " + what); }

    private static void inside(GpuBufferSlice part, GpuBuffer b) {
        if (part.offset() + part.length() > b.size()) throw new IllegalArgumentException("Bytes " + part.offset() + " to " + (part.offset() + part.length()) + " are more than the buffer of " + b.size() + " holds");
    }

    @Override public GpuBuffer.MappedView mapBuffer(GpuBuffer buffer, boolean read, boolean write) { return mapBuffer(buffer.slice(), read, write); }

    @Override public GpuBuffer.MappedView mapBuffer(GpuBufferSlice part, boolean read, boolean write) {
        outside();
        Buffer b = open(part.buffer());
        if (!read && !write) throw new IllegalArgumentException("At least read or write must be true");
        if (read && (b.usage() & GpuBuffer.USAGE_MAP_READ) == 0) throw new IllegalStateException("Buffer is not readable");
        if (write && (b.usage() & GpuBuffer.USAGE_MAP_WRITE) == 0) throw new IllegalStateException("Buffer is not writable");
        inside(part, b);
        b.arrive();
        return b.part(part.offset(), part.length());
    }

    @Override public void copyToBuffer(GpuBufferSlice from, GpuBufferSlice to) {
        outside();
        Buffer a = open(from.buffer()), b = open(to.buffer());
        needs(a, GpuBuffer.USAGE_COPY_SRC, "USAGE_COPY_SRC to be a source for a copy");
        needs(b, GpuBuffer.USAGE_COPY_DST, "USAGE_COPY_DST to be a destination for a copy");
        a.arrive();
        if (from.length() != to.length()) throw new IllegalArgumentException("Cannot copy from slice of size " + from.length() + " to slice of size " + to.length() + ", they must be equal");
        inside(from, a);
        inside(to, b);
        copying();
        a.used = b.used = b.written = work.now;
        if ((b.usage() & GpuBuffer.USAGE_MAP_READ) != 0) work.read = true;
        copy(work.main(), a.place, from.offset(), b.place, to.offset(), from.length());
    }

    // textures

    private void whole(GpuTexture t, int mip, int layer, int x, int y, int width, int height) {
        outside();
        if (mip < 0 || mip >= t.getMipLevels()) throw new IllegalArgumentException("Invalid mipLevel " + mip + ", must be >= 0 and < " + t.getMipLevels());
        if (x < 0 || y < 0 || x + width > t.getWidth(mip) || y + height > t.getHeight(mip))
            throw new IllegalArgumentException("Texture " + t.getLabel() + " (" + t.getWidth(mip) + "x" + t.getHeight(mip) + ") is not large enough for a rectangle of " + width + "x" + height + " at " + x + "x" + y + " (at mip level " + mip + ")");
        if (t.isClosed()) throw new IllegalStateException("Texture is closed");
        if (layer >= t.getDepthOrLayers()) throw new UnsupportedOperationException("Depth or layer is out of range, must be >= 0 and < " + t.getDepthOrLayers());
    }

    @Override public void writeToTexture(GpuTexture to, NativeImage image) {
        int w = to.getWidth(0), h = to.getHeight(0);
        if (image.getWidth() != w || image.getHeight() != h)
            throw new IllegalArgumentException("Cannot replace texture of size " + w + "x" + h + " with image of size " + image.getWidth() + "x" + image.getHeight());
        writeToTexture(to, image, 0, 0, 0, 0, w, h, 0, 0);
    }

    @Override public void writeToTexture(GpuTexture to, NativeImage image, int mip, int layer, int x, int y, int width, int height, int fromX, int fromY) {
        whole(to, mip, layer, x, y, width, height);
        if (fromX + width > image.getWidth() || fromY + height > image.getHeight())
            throw new IllegalArgumentException("Copy source (" + image.getWidth() + "x" + image.getHeight() + ") is not large enough to read a rectangle of " + width + "x" + height + " from " + fromX + "x" + fromY);
        int parts = image.format().components();
        write(gpu.real(to), image.getPointer() + ((long) fromY * image.getWidth() + fromX) * parts, (long) image.getWidth() * parts, parts, mip, layer, x, y, width, height);
    }

    @Override public void writeToTexture(GpuTexture to, ByteBuffer data, NativeImage.Format format, int mip, int layer, int x, int y, int width, int height) {
        whole(to, mip, layer, x, y, width, height);
        int parts = format.components();
        if ((long) width * height * parts > data.remaining())
            throw new IllegalArgumentException("Copy would overrun the source buffer (remaining length of " + data.remaining() + ", but copy is " + width + "x" + height + " of format " + format + ")");
        write(gpu.real(to), MemoryUtil.memAddress(data), (long) width * parts, parts, mip, layer, x, y, width, height);
    }

    void write(Texture t, long from, long line, int parts, int mip, int layer, int x, int y, int width, int height) {
        if ((t.usage() & GpuTexture.USAGE_COPY_DST) == 0) throw new IllegalStateException("Color texture must have USAGE_COPY_DST to be a destination for a write");
        if (width <= 0 || height <= 0 || mip >= t.sizes) return;
        int own = t.bytes;
        long to = work.room(width * height * own);
        long buffer = work.roomBuffer;
        int at = work.roomAt;
        if (parts == own && line == (long) width * own) MemoryUtil.memCopy(from, to, line * height);
        else if (parts == own) for (int i = 0; i < height; i++) MemoryUtil.memCopy(from + i * line, to + (long) i * width * own, (long) width * own);
        else spread(from, line, parts, to, own, width, height);

        // when all of it is new there's no need to fill it before
        if (t.clear && t.getMipLevels() == 1 && t.getDepthOrLayers() == 1 && width == t.getWidth(0) && height == t.getHeight(0)) t.clear = false;
        fillNow(t);
        VkCommandBuffer commands;
        if (t.used != work.now) {
            early(t);
            commands = work.first();
        } else {
            turn(t, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, false);
            stop();
            commands = work.main();
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VK10.vkCmdCopyBufferToImage(commands, buffer, t.handle, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, area(stack, t, at, mip, layer, x, y, width, height));
        }
        plenty();
    }

    /** Pictures with fewer or more colors than the texture has: those that aren't there are 0, and it's not see-through. */
    private static void spread(long from, long line, int parts, long to, int own, int width, int height) {
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            long a = from + y * line + (long) x * parts, b = to + ((long) y * width + x) * own;
            for (int i = 0; i < own; i++) MemoryUtil.memPutByte(b + i, i < parts ? MemoryUtil.memGetByte(a + i) : (byte) (i == 3 ? 255 : 0));
        }
    }

    private static VkBufferImageCopy.Buffer area(MemoryStack stack, Texture t, long at, int mip, int layer, int x, int y, int width, int height) {
        VkBufferImageCopy.Buffer area = VkBufferImageCopy.calloc(1, stack).bufferOffset(at);
        area.imageSubresource().set(t.aspect(), mip, layer, 1);
        area.imageOffset().set(x, y, 0);
        area.imageExtent().set(width, height, 1);
        return area;
    }

    @Override public void copyTextureToBuffer(GpuTexture from, GpuBuffer to, long at, Runnable done, int mip) {
        copyTextureToBuffer(from, to, at, done, mip, 0, 0, from.getWidth(mip), from.getHeight(mip));
    }

    @Override public void copyTextureToBuffer(GpuTexture from, GpuBuffer to, long at, Runnable done, int mip, int x, int y, int width, int height) {
        whole(from, mip, 0, x, y, width, height);
        if ((long) width * height * from.getFormat().pixelSize() + at > to.size())
            throw new IllegalArgumentException("Buffer of size " + to.size() + " is not large enough to hold " + width + "x" + height + " pixels (" + from.getFormat().pixelSize() + " bytes each) starting from offset " + at);
        if ((from.usage() & GpuTexture.USAGE_COPY_SRC) == 0) throw new IllegalArgumentException("Texture needs USAGE_COPY_SRC to be a source for a copy");
        needs(to, GpuBuffer.USAGE_COPY_DST, "USAGE_COPY_DST to be a destination for a copy");
        Texture t = gpu.real(from);
        Buffer b = open(to);
        copying();
        turn(t, VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, false);
        b.used = b.written = work.now;
        work.read = true;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VK10.vkCmdCopyImageToBuffer(work.main(), t.handle, VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, b.place, area(stack, t, at, mip, 0, x, y, width, height));
        }
        RenderSystem.queueFencedTask(done);
    }

    @Override public void copyTextureToTexture(GpuTexture from, GpuTexture to, int mip, int x, int y, int fromX, int fromY, int width, int height) {
        whole(to, mip, 0, x, y, width, height);
        whole(from, mip, 0, fromX, fromY, width, height);
        if ((from.usage() & GpuTexture.USAGE_COPY_SRC) == 0) throw new IllegalArgumentException("Texture needs USAGE_COPY_SRC to be a source for a copy");
        if ((to.usage() & GpuTexture.USAGE_COPY_DST) == 0) throw new IllegalArgumentException("Texture needs USAGE_COPY_DST to be a destination for a copy");
        Texture a = gpu.real(from), b = gpu.real(to);
        if (mip >= a.sizes || mip >= b.sizes) return;
        turn(a, VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, false);
        boolean all = b.getMipLevels() == 1 && width == b.getWidth(0) && height == b.getHeight(0);
        if (all) b.clear = false;
        turn(b, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, all);
        stop();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCopy.Buffer area = VkImageCopy.calloc(1, stack);
            area.srcSubresource().set(a.aspect(), mip, 0, 1);
            area.dstSubresource().set(b.aspect(), mip, 0, 1);
            area.srcOffset().set(fromX, fromY, 0);
            area.dstOffset().set(x, y, 0);
            area.extent().set(width, height, 1);
            VK10.vkCmdCopyImage(work.main(), a.handle, VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, b.handle, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, area);
        }
    }

    /** Copies a part of one to a part of another, bigger, smaller or upside down if that's what it says: left, bottom, right and top. */
    void blit(Texture a, int mipA, int[] from, Texture b, int mipB, int[] to, boolean smooth) {
        boolean same = a == b;
        if (same) {
            if (mipA == mipB) return;
            fillNow(a);
            turn(a, VK10.VK_IMAGE_LAYOUT_GENERAL, false);
        } else {
            turn(a, VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, false);
            turn(b, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, false);
        }
        stop();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageBlit.Buffer area = VkImageBlit.calloc(1, stack);
            area.srcSubresource().set(a.aspect(), mipA, 0, 1);
            area.dstSubresource().set(b.aspect(), mipB, 0, 1);
            area.srcOffsets(0).set(from[0], from[1], 0);
            area.srcOffsets(1).set(from[2], from[3], 1);
            area.dstOffsets(0).set(to[0], to[1], 0);
            area.dstOffsets(1).set(to[2], to[3], 1);
            VK10.vkCmdBlitImage(work.main(), a.handle, same ? VK10.VK_IMAGE_LAYOUT_GENERAL : VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,
                    b.handle, same ? VK10.VK_IMAGE_LAYOUT_GENERAL : VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, area, smooth && !a.depth() ? VK10.VK_FILTER_LINEAR : VK10.VK_FILTER_NEAREST);
        }
    }

    /** Makes the smaller sizes of it from the biggest one. */
    void shrink(Texture t) {
        if (t.sizes < 2 || t.depth()) return;
        turn(t, VK10.VK_IMAGE_LAYOUT_GENERAL, false);
        stop();
        VkCommandBuffer to = work.main();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            for (int i = 1; i < t.sizes; i++) {
                VkImageBlit.Buffer area = VkImageBlit.calloc(1, stack);
                area.srcSubresource().set(t.aspect(), i - 1, 0, t.getDepthOrLayers());
                area.dstSubresource().set(t.aspect(), i, 0, t.getDepthOrLayers());
                area.srcOffsets(1).set(Math.max(1, t.getWidth(i - 1)), Math.max(1, t.getHeight(i - 1)), 1);
                area.dstOffsets(1).set(Math.max(1, t.getWidth(i)), Math.max(1, t.getHeight(i)), 1);
                VK10.vkCmdBlitImage(to, t.handle, VK10.VK_IMAGE_LAYOUT_GENERAL, t.handle, VK10.VK_IMAGE_LAYOUT_GENERAL, area, VK10.VK_FILTER_LINEAR);
                Work.barrier(to, TRANSFER, WRITE, TRANSFER, READ | WRITE);
            }
        }
    }

    /** Copies a part of it to memory the game can read, once the card has done it. */
    Buffer read(Texture t, int mip, int x, int y, int width, int height) {
        Buffer b = new Buffer(gpu.card, work, GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) width * height * t.bytes, false);
        turn(t, VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, false);
        stop();
        b.used = b.written = work.now;
        work.read = true;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VK10.vkCmdCopyImageToBuffer(work.main(), t.handle, VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, b.place, area(stack, t, 0, mip, 0, x, y, width, height));
        }
        return b;
    }

    /** Waits until the card has done this. */
    void finish(long number) {
        if (number == work.now) {
            if (pass != null) throw new IllegalStateException("Can't wait for what's drawn right now");
            give();
        }
        work.until(number, Long.MAX_VALUE);
    }

    @Override public void presentTexture(GpuTextureView view) {
        outside();
        if (!view.texture().getFormat().hasColorAspect()) throw new IllegalStateException("Cannot present a non-color texture!");
        gpu.screen.show(this, (View) view);
        gpu.gl.shown((View) view);
    }

    /** Puts what mods drew over the whole window themselves on the screen. */
    void show() {
        View over = pass == null ? gpu.gl.window() : null;
        if (over != null) gpu.screen.show(this, over);
    }

    /** For copying from it to the screen. */
    void source(Texture t) {
        turn(t, VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, false);
        stop();
    }

    // the end of a load

    void give() {
        if (pass == null) keep();
        stop();
        for (Texture t : early) {
            change(work.first(), t.handle, t.aspect(), VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, t.earlyTo, TRANSFER, WRITE, ALL, VK10.VK_ACCESS_MEMORY_READ_BIT | VK10.VK_ACCESS_MEMORY_WRITE_BIT);
            t.early = false;
        }
        early.clear();
        settle();
        long picture = gpu.screen.wait(work);
        work.give(picture, TRANSFER, picture == 0 ? 0 : gpu.screen.done());
        draws.forget();
    }

    @Override public GpuFence createFence() {
        outside();
        long number = work.now;
        return new GpuFence() {
            private boolean closed;

            @Override public void close() { closed = true; }

            @Override public boolean awaitCompletion(long time) {
                if (closed) return true;
                if (number == work.now) {
                    if (time == 0 || pass != null) return false;
                    give();
                }
                return work.until(number, time);
            }
        };
    }

    @Override public GpuQuery timerQueryBegin() {
        RenderSystem.assertOnRenderThread();
        if (timer != null) throw new IllegalStateException("A timer query is already active");
        return timer = new Timer(gpu.card, work);
    }

    @Override public void timerQueryEnd(GpuQuery query) {
        RenderSystem.assertOnRenderThread();
        if (query != timer) throw new IllegalStateException("Mismatched or duplicate GpuQuery when ending timerQuery");
        timer.end();
        timer = null;
    }
}
