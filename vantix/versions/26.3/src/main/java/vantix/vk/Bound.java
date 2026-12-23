package vantix.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanUtils;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferViewCreateInfo;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkExtent2D;
import org.lwjgl.vulkan.VkOffset2D;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkViewport;
import org.lwjgl.vulkan.VkWriteDescriptorSet;
import vantix.Vantix;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * What the commands being written have set already. A draw only tells the card what's different from the draw before it:
 * the game sends every texture and buffer again when one of them changes. Only the game's own thread draws.
 */
public final class Bound {
    private Bound() {}

    /** Has the views the shaders look through at the numbers in a buffer. */
    public interface Views { long[] vantix$views(); }

    /** This one looks at what the game sends itself. */
    public static final boolean ON = !FabricLoader.getInstance().isModLoaded("vitrail");

    private static final int MOST = 32, SLOTS = 16, INFO = 24, VIEWS = 8;
    /** Room for what's handed over, used again each time since the driver has read it when the call returns. */
    private static final long WRITES = MemoryUtil.nmemCallocChecked(MOST, VkWriteDescriptorSet.SIZEOF), INFOS = MemoryUtil.nmemCallocChecked(MOST, INFO), TWO = MemoryUtil.nmemAllocChecked(16);

    private static long commands, pipeline, layout;
    private static final Object[] SENT = new Object[MOST];
    private static int sent;
    private static final long[] VERTICES = new long[SLOTS], VERTICES_AT = new long[SLOTS];
    private static long indices, indicesAt;
    private static int indexKind;
    private static final float[] VIEW = new float[6];
    private static boolean viewKnown, cutKnown;
    private static int cutX, cutY, cutWidth, cutHeight;
    /** Nothing is drawn for now, as a draw wants to look at something that's gone. */
    private static boolean hidden;
    private static String lastGone;

    /** New commands, or someone else wrote some. */
    public static void forget() {
        commands = pipeline = layout = indices = 0L;
        Arrays.fill(SENT, null);
        sent = 0;
        Arrays.fill(VERTICES, 0L);
        viewKnown = cutKnown = hidden = false;
    }

    private static void on(VkCommandBuffer now) {
        if (now.address() == commands) return;
        forget();
        commands = now.address();
    }

    public static boolean pipeline(VkCommandBuffer now, long next) {
        on(now);
        if (next == pipeline) return false;
        pipeline = next;
        return true;
    }

    public static void vertices(VkCommandBuffer now, int slot, long buffer, long at) {
        on(now);
        if (slot < SLOTS) {
            if (VERTICES[slot] == buffer && VERTICES_AT[slot] == at) return;
            VERTICES[slot] = buffer;
            VERTICES_AT[slot] = at;
        }
        MemoryUtil.memPutLong(TWO, buffer);
        MemoryUtil.memPutLong(TWO + 8, at);
        VK10.nvkCmdBindVertexBuffers(now, slot, 1, TWO, TWO + 8);
    }

    public static boolean indices(VkCommandBuffer now, long buffer, long at, int kind) {
        on(now);
        if (indices == buffer && indicesAt == at && indexKind == kind) return false;
        indices = buffer;
        indicesAt = at;
        indexKind = kind;
        return true;
    }

    public static boolean view(VkCommandBuffer now, VkViewport.Buffer to) {
        on(now);
        boolean same = viewKnown && VIEW[0] == to.x() && VIEW[1] == to.y() && VIEW[2] == to.width() && VIEW[3] == to.height() && VIEW[4] == to.minDepth() && VIEW[5] == to.maxDepth();
        if (same) return false;
        VIEW[0] = to.x();
        VIEW[1] = to.y();
        VIEW[2] = to.width();
        VIEW[3] = to.height();
        VIEW[4] = to.minDepth();
        VIEW[5] = to.maxDepth();
        return viewKnown = true;
    }

    public static boolean cut(VkCommandBuffer now, VkRect2D.Buffer to) {
        on(now);
        long at = to.address();
        int x = VkOffset2D.nx(at), y = VkOffset2D.ny(at), width = VkExtent2D.nwidth(at + VkRect2D.EXTENT), height = VkExtent2D.nheight(at + VkRect2D.EXTENT);
        if (cutKnown && x == cutX && y == cutY && width == cutWidth && height == cutHeight) return false;
        cutKnown = true;
        cutX = x;
        cutY = y;
        cutWidth = width;
        cutHeight = height;
        return !hidden;
    }

    private static void hide(VkCommandBuffer now, boolean on) {
        if (hidden == on) return;
        hidden = on;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkRect2D.Buffer to = VkRect2D.calloc(1, stack);
            if (!on) {
                to.offset().set(cutX, cutY);
                to.extent().set(cutWidth, cutHeight);
            }
            VK10.vkCmdSetScissor(now, 0, to);
        }
    }

    // What the shaders use

    /** Before the first piece for a draw. False if there's too much of it for here. */
    public static boolean start(VkCommandBuffer now, long nextLayout, int count) {
        if (count > MOST) return false;
        on(now);
        if (layout != nextLayout || sent != count) {
            layout = nextLayout;
            Arrays.fill(SENT, 0, sent, null);
            sent = count;
        }
        return true;
    }

    /** Whether this place holds something else now. */
    public static boolean differs(int place, Object value) { return !value.equals(SENT[place]); }

    /** If it's gone, the draw is left out: the game would crash, or the card would show anything. */
    public static boolean gone(VkCommandBuffer now, GpuTextureView view) {
        if (!view.isClosed()) return false;
        String name = view.texture().getLabel();
        if (!name.equals(lastGone)) Vantix.LOG.warn("Leaving out what's drawn with {}, which is closed", lastGone = name);
        // Sent again from the start next time.
        layout = 0L;
        hide(now, true);
        return true;
    }

    private static long write(int index, int place, int kind, Object value) {
        long write = WRITES + (long) index * VkWriteDescriptorSet.SIZEOF;
        VkWriteDescriptorSet.nsType(write, VK10.VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET);
        VkWriteDescriptorSet.ndstBinding(write, place);
        VkWriteDescriptorSet.ndescriptorCount(write, 1);
        VkWriteDescriptorSet.ndescriptorType(write, kind);
        SENT[place] = value;
        return write;
    }

    public static void buffer(int index, int place, GpuBufferSlice value) {
        long write = write(index, place, VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER, value), info = INFOS + (long) index * INFO;
        VkDescriptorBufferInfo.nbuffer(info, ((VulkanGpuBuffer) value.buffer()).vkBuffer());
        VkDescriptorBufferInfo.noffset(info, value.offset());
        VkDescriptorBufferInfo.nrange(info, value.length());
        MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PBUFFERINFO, info);
    }

    public static void texture(int index, int place, Object value, long view, long sampler) {
        long write = write(index, place, VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER, value), info = INFOS + (long) index * INFO;
        VkDescriptorImageInfo.nsampler(info, sampler);
        VkDescriptorImageInfo.nimageView(info, view);
        VkDescriptorImageInfo.nimageLayout(info, VK10.VK_IMAGE_LAYOUT_GENERAL);
        MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PIMAGEINFO, info);
    }

    public static void numbers(int index, int place, GpuBufferSlice value, int format, VulkanDevice device, VulkanCommandEncoder encoder) {
        long write = write(index, place, VK10.VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER, value), info = INFOS + (long) index * INFO;
        MemoryUtil.memPutLong(info, numbersView(value, format, device, encoder));
        MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PTEXELBUFFERVIEW, info);
    }

    /** The game makes a new view for every draw. Kept here with the buffer: where it starts, how long it is, the format, the view. */
    private static long numbersView(GpuBufferSlice value, int format, VulkanDevice device, VulkanCommandEncoder encoder) {
        long[] kept = value.buffer() instanceof Views views && !value.buffer().isClosed() ? views.vantix$views() : null;
        int free = -1;
        for (int i = 0; kept != null && i < kept.length; i += 4) {
            if (kept[i + 3] == 0L) {
                free = i;
                break;
            }
            if (kept[i] == value.offset() && kept[i + 1] == value.length() && kept[i + 2] == format) return kept[i + 3];
        }
        long made;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var out = stack.mallocLong(1);
            VkBufferViewCreateInfo info = VkBufferViewCreateInfo.calloc(stack).sType$Default().buffer(((VulkanGpuBuffer) value.buffer()).vkBuffer()).offset(value.offset()).range(value.length()).format(format);
            VulkanUtils.crashIfFailure(device, VK10.vkCreateBufferView(device.vkDevice(), info, null, out), "Couldn't make a buffer view");
            made = out.get(0);
        }
        if (free < 0) encoder.queueForDestroy(() -> VK10.vkDestroyBufferView(device.vkDevice(), made, null));
        else {
            kept[free] = value.offset();
            kept[free + 1] = value.length();
            kept[free + 2] = format;
            kept[free + 3] = made;
        }
        return made;
    }

    public static long[] roomForViews() { return new long[VIEWS * 4]; }

    /** Hands over what was written. Cards without pushing need all of it each time, see {@link #wantsAll}. */
    public static void send(VkCommandBuffer now, int count, long set, VulkanDevice device) {
        hide(now, false);
        if (count == 0) return;
        if (Rendering.push) {
            KHRPushDescriptor.nvkCmdPushDescriptorSetKHR(now, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, layout, 0, count, WRITES);
            return;
        }
        long made = Rendering.set(device, set);
        for (int i = 0; i < count; i++) VkWriteDescriptorSet.ndstSet(WRITES + (long) i * VkWriteDescriptorSet.SIZEOF, made);
        VK10.nvkUpdateDescriptorSets(device.vkDevice(), count, WRITES, 0, 0L);
        MemoryUtil.memPutLong(TWO, made);
        VK10.nvkCmdBindDescriptorSets(now, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, layout, 0, 1, TWO, 0, 0L);
    }

    public static boolean wantsAll() { return !Rendering.push; }

    // Numbers sent along with a draw

    /** Straight to the driver. It only writes them down, so Java needn't be told that it's away for that. */
    private static final MethodHandle NUMBERS = numbers();

    private static MethodHandle numbers() {
        try {
            return Linker.nativeLinker().downcallHandle(FunctionDescriptor.ofVoid(ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG), Linker.Option.critical(false));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static MemorySegment to = MemorySegment.NULL;

    /** False if the game has to do it itself. */
    public static boolean numbers(VkCommandBuffer now, long layout, int stages, int at, ByteBuffer what) {
        if (NUMBERS == null) return false;
        long call = now.getCapabilities().vkCmdPushConstants;
        if (to.address() != call) to = MemorySegment.ofAddress(call);
        try {
            NUMBERS.invokeExact(to, now.address(), layout, stages, at, what.remaining(), MemoryUtil.memAddress(what));
            return true;
        } catch (Throwable e) {
            return false;
        }
    }
}
