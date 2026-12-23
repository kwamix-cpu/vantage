package vantix.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.fabricmc.loader.api.FabricLoader;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkClearAttachment;
import org.lwjgl.vulkan.VkClearRect;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier2;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;
import org.lwjgl.vulkan.VkRenderingInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Fewer and bigger steps for the graphics card. The game draws in many short passes, and makes the card finish everything
 * after each of them, after each clear and after each upload. Here
 * <ul>
 * <li>a pass is left running when it ends, and goes on if the next one draws onto the same things;
 * <li>a clear waits for the pass that draws there, which can start out clear for almost nothing;
 * <li>uploads that have nothing to do with each other share one wait;
 * <li>what's drawn onto is laid out for that, so the card can keep it packed, until something looks at it.
 * </ul>
 */
public final class Passes {
    /** The game's side of it. */
    public interface Host {
        /** The game's own way to get at the commands. */
        VkCommandBuffer vantix$commands();
        /** Those being written now, or null. */
        VkCommandBuffer vantix$now();
        VulkanRenderPass vantix$pass();
        void vantix$pass(VulkanRenderPass pass);
        void vantix$clear(MemoryStack stack, GpuTexture texture, Vector4fc color, double depth);
        Passes vantix$passes();
    }

    public static final boolean SHADERS = FabricLoader.getInstance().isModLoaded("iris");
    /** Shader mods write commands of their own in between, and count on the game's steps. */
    public static final boolean ON = !SHADERS && !Boolean.getBoolean("vantix.vulkan.plain");
    private static final int GENERAL = VK10.VK_IMAGE_LAYOUT_GENERAL, NVIDIA = 0x10DE;

    private final VulkanCommandEncoder encoder;
    private final Host host;
    private final VulkanDevice device;
    /** NVIDIA's cards don't care for layouts, so changing them is only more work there. */
    private final boolean layouts;

    /** Ended for the game, still running on the card. */
    private VulkanRenderPass left;
    private RenderPassDescriptor leftOnto;
    private RenderPassDescriptor onto;
    private long run;
    /** The pass open now went on from another one. */
    private boolean joined;
    /** The pass open now looks at what it draws onto. */
    private boolean mixed;
    private boolean ending;
    /** Above 0 the one asking for commands has seen to everything. */
    private int seen;

    private final List<GpuTexture> toClear = new ArrayList<>();
    private final Spans spans = new Spans();
    private boolean waiting;

    public Passes(VulkanCommandEncoder encoder, VulkanDevice device) {
        this.encoder = encoder;
        this.host = (Host) encoder;
        this.device = device;
        layouts = device.vkDevice().getPhysicalDevice() != null && maker(device) != NVIDIA;
    }

    private static int maker(VulkanDevice device) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var about = org.lwjgl.vulkan.VkPhysicalDeviceProperties.malloc(stack);
            VK10.vkGetPhysicalDeviceProperties(device.vkDevice().getPhysicalDevice(), about);
            return about.vendorID();
        }
    }

    private static Look look(GpuTexture texture) { return ((Look.Of) texture).vantix$look(); }

    /** Something is about to be told to the card. */
    public void beforeCommand() {
        if (seen > 0) return;
        endLeft();
        if (waiting) barrier();
    }

    /** These commands are done, so nothing can be left over. */
    public void beforeEnd() {
        endLeft();
        for (int i = 0; i < toClear.size(); i++) if (look(toClear.get(i)).toClear && !toClear.get(i).isClosed()) settle(toClear.get(i));
        toClear.clear();
        if (waiting) barrier();
    }

    private void barrier() {
        waiting = false;
        spans.clear();
        wait(host.vantix$now());
    }

    private static void wait(VkCommandBuffer commands) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VulkanCommandEncoder.memoryBarrier(commands, stack);
        }
    }

    // Clears

    public void clear(GpuTexture texture, Vector4fc color, double depth) {
        Look look = look(texture);
        if (color != null) look.color.set(color);
        look.depth = depth;
        if (!look.toClear) toClear.add(texture);
        look.toClear = true;
    }

    /** Someone is about to use the texture itself, and finds it as the game would have left it. */
    public void asked(VulkanGpuTexture texture) {
        if (!look(texture).plain() && host.vantix$pass() == null) settle(texture);
    }

    private void settle(GpuTexture texture) {
        Look look = look(texture);
        if (look.plain()) return;
        VkCommandBuffer commands = host.vantix$commands();
        // Ending what was left running may have been all of it.
        boolean clear = look.toClear;
        look.toClear = false;
        if (look.layout != GENERAL) {
            int from = clear && whole(texture) ? VK10.VK_IMAGE_LAYOUT_UNDEFINED : look.layout;
            look.layout = GENERAL;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkImageMemoryBarrier2.Buffer change = VkImageMemoryBarrier2.calloc(1, stack);
                change(change.get(0), texture, from, GENERAL);
                Rendering.barrier(commands, VkDependencyInfo.calloc(stack).sType$Default().pImageMemoryBarriers(change));
            }
        }
        if (!clear) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            host.vantix$clear(stack, texture, texture.getFormat().hasColorAspect() ? look.color : null, look.depth);
        }
        wait(commands);
    }

    // Passes

    /** Before the game starts a pass: whether it can go on from the one left running. */
    public boolean start(RenderPassDescriptor next) {
        joined = goesOn(next);
        if (joined) {
            device.instance().debug().endDebugGroup(host.vantix$now());
            seen++;
        }
        return joined;
    }

    public void started(RenderPassDescriptor next) {
        if (joined) {
            seen--;
            left = null;
            leftOnto = null;
        }
        onto = next;
        mixed = false;
    }

    private boolean goesOn(RenderPassDescriptor next) {
        if (left == null || waiting) return false;
        RenderPassDescriptor last = leftOnto;
        List<RenderPassDescriptor.Attachment<Optional<Vector4fc>>> colors = next.colorAttachments(), before = last.colorAttachments();
        if (!next.renderArea().equals(last.renderArea()) || colors.size() != before.size()) return false;
        for (int i = 0; i < colors.size(); i++) {
            var color = colors.get(i);
            var other = before.get(i);
            if (color == null || other == null) {
                if (color != other) return false;
            } else if (color.textureView() != other.textureView() || color.clearValue().isPresent() || look(color.textureView().texture()).toClear) return false;
        }
        var depth = next.depthAttachment();
        var other = last.depthAttachment();
        if (depth == null || other == null) return depth == other;
        return depth.textureView() == other.textureView() && (!look(depth.textureView().texture()).toClear || whole(depth.textureView(), next.renderArea()));
    }

    /** Where the game tells the card to start drawing. Fills in what waited for this. */
    public void begin(VkCommandBuffer commands, VkRenderingInfo what, RenderPassDescriptor next) {
        var depth = next.depthAttachment();
        if (joined) {
            if (depth == null) return;
            Look look = look(depth.textureView().texture());
            if (!look.toClear && depth.clearValue().isEmpty()) return;
            double to = depth.clearValue().isPresent() ? depth.clearValue().getAsDouble() : look.depth;
            look.toClear = false;
            clearDepth(commands, next.renderArea(), (float) to);
            return;
        }
        run++;
        var colors = next.colorAttachments();
        for (int i = 0; i < colors.size(); i++) if (colors.get(i) != null) unlessWhole(colors.get(i).textureView(), next);
        if (depth != null) unlessWhole(depth.textureView(), next);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageMemoryBarrier2.Buffer changes = VkImageMemoryBarrier2.calloc(colors.size() + 1, stack);
            for (int i = 0; i < colors.size(); i++) if (colors.get(i) != null) onto(what.pColorAttachments().get(i), colors.get(i).textureView(), next, changes, VK10.VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);
            if (depth != null) onto(what.pDepthAttachment(), depth.textureView(), next, changes, VK10.VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);
            if (changes.flip().hasRemaining()) Rendering.barrier(commands, VkDependencyInfo.calloc(stack).sType$Default().pImageMemoryBarriers(changes));
        }
        Rendering.begin(device, commands, what, next);
    }

    private void unlessWhole(GpuTextureView view, RenderPassDescriptor next) {
        if (look(view.texture()).toClear && !whole(view, next.renderArea())) settle(view.texture());
    }

    private void onto(VkRenderingAttachmentInfo how, GpuTextureView view, RenderPassDescriptor next, VkImageMemoryBarrier2.Buffer changes, int best) {
        GpuTexture texture = view.texture();
        Look look = look(texture);
        if (look.toClear) {
            look.toClear = false;
            if (how.loadOp() != VK10.VK_ATTACHMENT_LOAD_OP_CLEAR) {
                how.loadOp(VK10.VK_ATTACHMENT_LOAD_OP_CLEAR);
                if (texture.getFormat().hasColorAspect()) how.clearValue().color().float32(0, look.color.x).float32(1, look.color.y).float32(2, look.color.z).float32(3, look.color.w);
                else how.clearValue().depthStencil().depth((float) look.depth);
            }
        }
        if (layouts && look.layout == GENERAL && !look.mixed && how.loadOp() == VK10.VK_ATTACHMENT_LOAD_OP_CLEAR && whole(view, next.renderArea())) {
            look.layout = best;
            change(changes.get(), texture, VK10.VK_IMAGE_LAYOUT_UNDEFINED, best);
        }
        how.imageLayout(look.layout);
        look.run = run;
    }

    /** The game is done with a pass. Whether it's left running. */
    public boolean leave() {
        VulkanRenderPass pass = host.vantix$pass();
        if (ending || pass == null || onto == null || mixed) {
            onto = null;
            return false;
        }
        left = pass;
        leftOnto = onto;
        onto = null;
        host.vantix$pass(null);
        return true;
    }

    private void endLeft() {
        if (left == null) return;
        VulkanRenderPass pass = left;
        left = null;
        leftOnto = null;
        host.vantix$pass(pass);
        ending = true;
        try {
            encoder.submitRenderPass();
        } finally {
            ending = false;
        }
    }

    /** The pass open now is going to look at this. */
    public void looksAt(GpuTextureView view) {
        if (onto == null) return;
        GpuTexture texture = view.texture();
        Look look = look(texture);
        boolean drawnOnto = look.run == run;
        if (look.plain() && !drawnOnto) return;
        if (drawnOnto) {
            mixed = true;
            look.mixed = true;
            if (look.plain() && !joined) return;
        }
        // The card has to finish what's drawn before this can be looked at.
        VkCommandBuffer commands = host.vantix$now();
        Rendering.end(commands);
        settle(texture);
        wait(commands);
        again(commands);
    }

    /** Goes on with the pass open now, onto what's there already. */
    private void again(VkCommandBuffer commands) {
        joined = false;
        run++;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var colors = onto.colorAttachments();
            VkRenderingAttachmentInfo.Buffer infos = VkRenderingAttachmentInfo.calloc(colors.size(), stack);
            for (int i = 0; i < colors.size(); i++) {
                VkRenderingAttachmentInfo info = infos.get(i).sType$Default().loadOp(VK10.VK_ATTACHMENT_LOAD_OP_DONT_CARE).storeOp(VK10.VK_ATTACHMENT_STORE_OP_DONT_CARE);
                if (colors.get(i) != null) again(info, colors.get(i).textureView());
            }
            RenderPass.RenderArea area = onto.renderArea();
            VkRect2D where = VkRect2D.calloc(stack);
            where.offset().set(area.x(), area.y());
            where.extent().set(area.width(), area.height());
            VkRenderingInfo what = VkRenderingInfo.calloc(stack).sType$Default().renderArea(where).layerCount(1).pColorAttachments(infos);
            if (onto.depthAttachment() != null) {
                VkRenderingAttachmentInfo info = VkRenderingAttachmentInfo.calloc(stack).sType$Default();
                again(info, onto.depthAttachment().textureView());
                what.pDepthAttachment(info);
            }
            Rendering.begin(device, commands, what, onto);
        }
    }

    private void again(VkRenderingAttachmentInfo info, GpuTextureView view) {
        Look look = look(view.texture());
        look.run = run;
        info.imageView(((VulkanGpuTextureView) view).vkImageView()).imageLayout(look.layout).loadOp(VK10.VK_ATTACHMENT_LOAD_OP_LOAD).storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE);
    }

    private static void clearDepth(VkCommandBuffer commands, RenderPass.RenderArea area, float depth) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkClearRect.Buffer where = VkClearRect.calloc(1, stack).layerCount(1);
            where.rect().offset().set(area.x(), area.y());
            where.rect().extent().set(area.width(), area.height());
            VkClearAttachment.Buffer what = VkClearAttachment.calloc(1, stack).aspectMask(VK10.VK_IMAGE_ASPECT_DEPTH_BIT);
            what.clearValue().depthStencil().depth(depth);
            VK10.vkCmdClearAttachments(commands, what, where);
        }
    }

    private static boolean whole(GpuTextureView view, RenderPass.RenderArea area) {
        return whole(view.texture()) && area.x() == 0 && area.y() == 0 && area.width() == view.getWidth(0) && area.height() == view.getHeight(0);
    }

    /** One picture and nothing else in it. */
    private static boolean whole(GpuTexture texture) { return texture.getMipLevels() == 1 && texture.getDepthOrLayers() == 1 && !texture.getFormat().hasStencilAspect(); }

    private static void change(VkImageMemoryBarrier2 change, GpuTexture texture, int from, int to) {
        change.sType$Default().srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_ALL_COMMANDS_BIT_KHR).dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_ALL_COMMANDS_BIT_KHR)
                .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_MEMORY_WRITE_BIT_KHR)
                .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_MEMORY_READ_BIT_KHR | KHRSynchronization2.VK_ACCESS_2_MEMORY_WRITE_BIT_KHR)
                .oldLayout(from).newLayout(to).srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED).image(((Image) texture).vantix$image());
        change.subresourceRange().aspectMask(texture.getFormat().hasColorAspect() ? VK10.VK_IMAGE_ASPECT_COLOR_BIT : VK10.VK_IMAGE_ASPECT_DEPTH_BIT)
                .levelCount(texture.getMipLevels()).layerCount(texture.getDepthOrLayers());
    }

    /** The texture on the card, without {@link #asked}. */
    public interface Image { long vantix$image(); }

    // Uploads

    /** A copy into one buffer, and out of another if there is one (0 is none). */
    public void copy(long into, long at, long length, long from, long fromAt) {
        endLeft();
        if (waiting && (spans.meets(into, at, at + length, true) || from != 0L && spans.meets(from, fromAt, fromAt + length, false))) barrier();
        spans.add(into, at, at + length, true);
        if (from != 0L) spans.add(from, fromAt, fromAt + length, false);
        seen++;
    }

    /** Where the game would wait for the copy. The first who does it waits for all. */
    public void copied() { waiting = true; }

    public void copyDone() {
        seen--;
        if (spans.full()) barrier();
    }
}
