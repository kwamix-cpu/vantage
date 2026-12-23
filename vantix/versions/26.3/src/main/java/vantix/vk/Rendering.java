package vantix.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanUtils;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRDynamicRendering;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkAttachmentDescription;
import org.lwjgl.vulkan.VkAttachmentReference;
import org.lwjgl.vulkan.VkBufferMemoryBarrier;
import org.lwjgl.vulkan.VkBufferMemoryBarrier2;
import org.lwjgl.vulkan.VkClearValue;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferSubmitInfo;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkDescriptorPoolCreateInfo;
import org.lwjgl.vulkan.VkDescriptorPoolSize;
import org.lwjgl.vulkan.VkDescriptorSetAllocateInfo;
import org.lwjgl.vulkan.VkFramebufferCreateInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier;
import org.lwjgl.vulkan.VkImageMemoryBarrier2;
import org.lwjgl.vulkan.VkMemoryBarrier;
import org.lwjgl.vulkan.VkMemoryBarrier2;
import org.lwjgl.vulkan.VkPipelineRenderingCreateInfoKHR;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkRenderPassBeginInfo;
import org.lwjgl.vulkan.VkRenderPassCreateInfo;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;
import org.lwjgl.vulkan.VkRenderingInfo;
import org.lwjgl.vulkan.VkSemaphoreSubmitInfo;
import org.lwjgl.vulkan.VkSubmitInfo;
import org.lwjgl.vulkan.VkSubmitInfo2;
import org.lwjgl.vulkan.VkSubpassDescription;
import org.lwjgl.vulkan.VkTimelineSemaphoreSubmitInfo;
import vantix.Vantix;

import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The game only starts on Vulkan if the card has three newer additions to it. Older cards can do the same work the way
 * Vulkan did it before, so here each of the three is only used where it's there.
 */
public final class Rendering {
    private Rendering() {}

    public static final String LOOSE = "VK_KHR_dynamic_rendering", PUSH = "VK_KHR_push_descriptor", SYNC = "VK_KHR_synchronization2";
    /** To try the older ways on a newer card. */
    public static final boolean OLD = Boolean.getBoolean("vantix.vulkan.old");

    /** Drawing without saying beforehand what's drawn onto. */
    private static boolean loose = true;
    /** Handing over what a draw uses without making a set of it first. */
    static boolean push = true;
    private static boolean sync = true;

    public static void with(Set<String> additions) {
        loose = additions.contains(LOOSE);
        push = additions.contains(PUSH);
        sync = additions.contains(SYNC);
        if (!loose || !push || !sync) Vantix.LOG.info("This graphics card is missing {}{}{}, using what Vulkan had before", loose ? "" : LOOSE + " ", push ? "" : PUSH + " ", sync ? "" : SYNC + " ");
    }

    // Drawing onto textures

    /** What's drawn onto: the format, what happens to what was there, and the layout of each. A colour that isn't there is 0, 0, 0. */
    private record Kind(List<Integer> onto, boolean depth) {}

    private static final Object2LongOpenHashMap<Kind> KINDS = new Object2LongOpenHashMap<>();
    private static final Object2LongOpenHashMap<LongArrayList> FRAMES = new Object2LongOpenHashMap<>();

    public static void begin(VulkanDevice device, VkCommandBuffer commands, VkRenderingInfo what, RenderPassDescriptor onto) {
        if (loose) {
            KHRDynamicRendering.vkCmdBeginRenderingKHR(commands, what);
            return;
        }
        int colors = onto.colorAttachments().size();
        List<Integer> kinds = new ArrayList<>();
        LongArrayList frame = new LongArrayList();
        frame.add(0L);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkClearValue.Buffer clears = VkClearValue.calloc(colors + 1, stack);
            GpuTextureView any = null;
            for (int i = 0; i < colors; i++) {
                if (onto.colorAttachments().get(i) == null) {
                    kinds.addAll(List.of(0, 0, 0));
                    continue;
                }
                any = onto.colorAttachments().get(i).textureView();
                add(kinds, frame, clears, any.texture(), what.pColorAttachments().get(i));
            }
            if (onto.depthAttachment() != null) {
                GpuTextureView depth = onto.depthAttachment().textureView();
                if (any == null) any = depth;
                add(kinds, frame, clears, depth.texture(), what.pDepthAttachment());
            }
            long pass = pass(device, new Kind(kinds, onto.depthAttachment() != null));
            int width = any.getWidth(0), height = any.getHeight(0);
            frame.set(0, pass);
            commands(commands, pass, frame(device, frame, width, height), what, clears.flip(), stack);
        }
    }

    private static void add(List<Integer> kinds, LongArrayList frame, VkClearValue.Buffer clears, GpuTexture texture, VkRenderingAttachmentInfo how) {
        kinds.addAll(List.of(VulkanConst.toVk(texture.getFormat()), how.loadOp(), how.imageLayout()));
        frame.add(how.imageView());
        clears.put(how.clearValue());
    }

    private static void commands(VkCommandBuffer commands, long pass, long frame, VkRenderingInfo what, VkClearValue.Buffer clears, MemoryStack stack) {
        VkRenderPassBeginInfo info = VkRenderPassBeginInfo.calloc(stack).sType$Default().renderPass(pass).framebuffer(frame).renderArea(what.renderArea()).pClearValues(clears);
        VK10.vkCmdBeginRenderPass(commands, info, VK10.VK_SUBPASS_CONTENTS_INLINE);
    }

    public static void end(VkCommandBuffer commands) {
        if (loose) KHRDynamicRendering.vkCmdEndRenderingKHR(commands);
        else VK10.vkCmdEndRenderPass(commands);
    }

    /** A frame is kept for as long as everything it draws onto is. */
    private static long frame(VulkanDevice device, LongArrayList what, int width, int height) {
        long kept = FRAMES.getLong(what);
        if (kept != 0L) return kept;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer views = stack.mallocLong(what.size() - 1), made = stack.mallocLong(1);
            for (int i = 1; i < what.size(); i++) views.put(i - 1, what.getLong(i));
            VkFramebufferCreateInfo info = VkFramebufferCreateInfo.calloc(stack).sType$Default().renderPass(what.getLong(0)).pAttachments(views).width(width).height(height).layers(1);
            VulkanUtils.crashIfFailure(device, VK10.vkCreateFramebuffer(device.vkDevice(), info, null, made), "Couldn't make a framebuffer");
            FRAMES.put(what, made.get(0));
            return made.get(0);
        }
    }

    /** A view is about to go, and the frames with it have to go first. */
    public static void gone(VulkanDevice device, long view) {
        if (FRAMES.isEmpty()) return;
        VulkanCommandEncoder encoder = device.createCommandEncoder();
        for (var each = FRAMES.object2LongEntrySet().fastIterator(); each.hasNext(); ) {
            Object2LongMap.Entry<LongArrayList> frame = each.next();
            if (frame.getKey().indexOf(view) < 1) continue;
            long old = frame.getLongValue();
            encoder.queueForDestroy(() -> VK10.vkDestroyFramebuffer(device.vkDevice(), old, null));
            each.remove();
        }
    }

    /** The pass a pipeline is made for. Only the formats matter for whether it fits. Null is where nothing has to be said. */
    public static Long pass(VulkanDevice device, long rendering) {
        if (loose) return null;
        VkPipelineRenderingCreateInfoKHR info = VkPipelineRenderingCreateInfoKHR.create(rendering);
        List<Integer> kinds = new ArrayList<>();
        IntBuffer formats = info.pColorAttachmentFormats();
        for (int i = 0; i < info.colorAttachmentCount(); i++) kinds.addAll(formats.get(i) == 0 ? List.of(0, 0, 0) : List.of(formats.get(i), VK10.VK_ATTACHMENT_LOAD_OP_LOAD, VK10.VK_IMAGE_LAYOUT_GENERAL));
        boolean depth = info.depthAttachmentFormat() != 0;
        if (depth) kinds.addAll(List.of(info.depthAttachmentFormat(), VK10.VK_ATTACHMENT_LOAD_OP_LOAD, VK10.VK_IMAGE_LAYOUT_GENERAL));
        return pass(device, new Kind(kinds, depth));
    }

    private static synchronized long pass(VulkanDevice device, Kind kind) {
        long kept = KINDS.getLong(kind);
        if (kept != 0L) return kept;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int all = kind.onto.size() / 3, colors = kind.depth ? all - 1 : all, used = 0;
            VkAttachmentDescription.Buffer onto = VkAttachmentDescription.calloc(all, stack);
            VkAttachmentReference.Buffer refs = VkAttachmentReference.calloc(colors, stack);
            VkAttachmentReference depth = VkAttachmentReference.calloc(stack);
            for (int i = 0; i < all; i++) {
                int format = kind.onto.get(i * 3), layout = kind.onto.get(i * 3 + 2);
                VkAttachmentReference ref = i < colors ? refs.get(i) : depth;
                if (format == 0) {
                    ref.attachment(VK10.VK_ATTACHMENT_UNUSED);
                    continue;
                }
                ref.attachment(used).layout(layout);
                onto.get(used++).format(format).samples(VK10.VK_SAMPLE_COUNT_1_BIT).loadOp(kind.onto.get(i * 3 + 1)).storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE)
                        .stencilLoadOp(VK10.VK_ATTACHMENT_LOAD_OP_LOAD).stencilStoreOp(VK10.VK_ATTACHMENT_STORE_OP_STORE).initialLayout(layout).finalLayout(layout);
            }
            VkSubpassDescription.Buffer sub = VkSubpassDescription.calloc(1, stack).pipelineBindPoint(VK10.VK_PIPELINE_BIND_POINT_GRAPHICS).colorAttachmentCount(colors).pColorAttachments(refs);
            if (kind.depth) sub.pDepthStencilAttachment(depth);
            LongBuffer made = stack.mallocLong(1);
            VkRenderPassCreateInfo info = VkRenderPassCreateInfo.calloc(stack).sType$Default().pAttachments(onto.limit(used)).pSubpasses(sub);
            VulkanUtils.crashIfFailure(device, VK10.vkCreateRenderPass(device.vkDevice(), info, null, made), "Couldn't make a render pass");
            KINDS.put(kind, made.get(0));
            return made.get(0);
        }
    }

    // What a draw uses

    private static final LongArrayList SPARE = new LongArrayList();
    private static final int SETS = 1024;
    private static long pool;

    /** A new set of this kind, good until this picture is on its way. */
    static long set(VulkanDevice device, long kind) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer made = stack.mallocLong(1);
            if (pool != 0L) {
                if (set(device, kind, made, stack) == VK10.VK_SUCCESS) return made.get(0);
                sent(device);
            }
            pool = SPARE.isEmpty() ? pool(device) : SPARE.removeLong(SPARE.size() - 1);
            VulkanUtils.crashIfFailure(device, set(device, kind, made, stack), "Couldn't make a descriptor set");
            return made.get(0);
        }
    }

    private static int set(VulkanDevice device, long kind, LongBuffer made, MemoryStack stack) {
        return VK10.vkAllocateDescriptorSets(device.vkDevice(), VkDescriptorSetAllocateInfo.calloc(stack).sType$Default().descriptorPool(pool).pSetLayouts(stack.longs(kind)), made);
    }

    private static long pool(VulkanDevice device) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorPoolSize.Buffer sizes = VkDescriptorPoolSize.calloc(3, stack);
            sizes.get(0).type(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(SETS * 4);
            sizes.get(1).type(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(SETS * 4);
            sizes.get(2).type(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER).descriptorCount(SETS / 8);
            LongBuffer made = stack.mallocLong(1);
            VulkanUtils.crashIfFailure(device, VK10.vkCreateDescriptorPool(device.vkDevice(), VkDescriptorPoolCreateInfo.calloc(stack).sType$Default().maxSets(SETS).pPoolSizes(sizes), null, made), "Couldn't make a descriptor pool");
            return made.get(0);
        }
    }

    /** The sets so far can be used again once the card is done with this picture. */
    public static void sent(VulkanDevice device) {
        if (pool == 0L) return;
        long used = pool;
        pool = 0L;
        device.createCommandEncoder().queueForDestroy(() -> {
            VK10.vkResetDescriptorPool(device.vkDevice(), used, 0);
            SPARE.add(used);
        });
    }

    /** The game is closing, and the card is done. */
    public static void close(VulkanDevice device) {
        if (pool != 0L) SPARE.add(pool);
        pool = 0L;
        for (long old : SPARE) VK10.vkDestroyDescriptorPool(device.vkDevice(), old, null);
        SPARE.clear();
        for (long old : FRAMES.values()) VK10.vkDestroyFramebuffer(device.vkDevice(), old, null);
        FRAMES.clear();
        for (long old : KINDS.values()) VK10.vkDestroyRenderPass(device.vkDevice(), old, null);
        KINDS.clear();
    }

    // Waiting for each other

    /** Nothing to wait for has a name of its own in the older way. */
    private static int stage(long stage, int nothing) { return stage == 0L ? nothing : (int) stage; }

    public static void barrier(VkCommandBuffer commands, VkDependencyInfo what) {
        if (sync) {
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(commands, what);
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long before = 0L, after = 0L;
            VkMemoryBarrier2.Buffer all = what.pMemoryBarriers();
            VkMemoryBarrier.Buffer oldAll = all == null ? null : VkMemoryBarrier.calloc(all.remaining(), stack);
            for (int i = 0; all != null && i < all.remaining(); i++) {
                VkMemoryBarrier2 one = all.get(i);
                before |= one.srcStageMask();
                after |= one.dstStageMask();
                oldAll.get(i).sType$Default().srcAccessMask((int) one.srcAccessMask()).dstAccessMask((int) one.dstAccessMask());
            }
            VkBufferMemoryBarrier2.Buffer buffers = what.pBufferMemoryBarriers();
            VkBufferMemoryBarrier.Buffer oldBuffers = buffers == null ? null : VkBufferMemoryBarrier.calloc(buffers.remaining(), stack);
            for (int i = 0; buffers != null && i < buffers.remaining(); i++) {
                VkBufferMemoryBarrier2 one = buffers.get(i);
                before |= one.srcStageMask();
                after |= one.dstStageMask();
                oldBuffers.get(i).sType$Default().srcAccessMask((int) one.srcAccessMask()).dstAccessMask((int) one.dstAccessMask()).srcQueueFamilyIndex(one.srcQueueFamilyIndex())
                        .dstQueueFamilyIndex(one.dstQueueFamilyIndex()).buffer(one.buffer()).offset(one.offset()).size(one.size());
            }
            VkImageMemoryBarrier2.Buffer images = what.pImageMemoryBarriers();
            VkImageMemoryBarrier.Buffer oldImages = images == null ? null : VkImageMemoryBarrier.calloc(images.remaining(), stack);
            for (int i = 0; images != null && i < images.remaining(); i++) {
                VkImageMemoryBarrier2 one = images.get(i);
                before |= one.srcStageMask();
                after |= one.dstStageMask();
                oldImages.get(i).sType$Default().srcAccessMask((int) one.srcAccessMask()).dstAccessMask((int) one.dstAccessMask()).oldLayout(one.oldLayout()).newLayout(one.newLayout())
                        .srcQueueFamilyIndex(one.srcQueueFamilyIndex()).dstQueueFamilyIndex(one.dstQueueFamilyIndex()).image(one.image()).subresourceRange(one.subresourceRange());
            }
            VK10.vkCmdPipelineBarrier(commands, stage(before, VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT), stage(after, VK10.VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT), what.dependencyFlags(), oldAll, oldBuffers, oldImages);
        }
    }

    public static void time(VkCommandBuffer commands, long stage, long into, int at) {
        if (sync) KHRSynchronization2.vkCmdWriteTimestamp2KHR(commands, stage, into, at);
        else VK10.vkCmdWriteTimestamp(commands, stage(stage, VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT), into, at);
    }

    public static int send(VkQueue queue, VkSubmitInfo2.Buffer what, long fence) {
        if (sync) return KHRSynchronization2.vkQueueSubmit2KHR(queue, what, fence);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSubmitInfo.Buffer old = VkSubmitInfo.calloc(what.remaining(), stack);
            for (int i = 0; i < what.remaining(); i++) {
                VkSubmitInfo2 one = what.get(what.position() + i);
                VkSemaphoreSubmitInfo.Buffer waits = one.pWaitSemaphoreInfos(), signals = one.pSignalSemaphoreInfos();
                VkCommandBufferSubmitInfo.Buffer commands = one.pCommandBufferInfos();
                int waiting = waits == null ? 0 : waits.remaining(), signalling = signals == null ? 0 : signals.remaining(), running = commands == null ? 0 : commands.remaining();
                LongBuffer wait = stack.mallocLong(waiting), waitFor = stack.mallocLong(waiting), signal = stack.mallocLong(signalling), signalTo = stack.mallocLong(signalling);
                IntBuffer stages = stack.mallocInt(waiting);
                PointerBuffer run = stack.mallocPointer(running);
                for (int j = 0; j < waiting; j++) {
                    wait.put(j, waits.get(j).semaphore());
                    waitFor.put(j, waits.get(j).value());
                    stages.put(j, stage(waits.get(j).stageMask(), VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT));
                }
                for (int j = 0; j < signalling; j++) {
                    signal.put(j, signals.get(j).semaphore());
                    signalTo.put(j, signals.get(j).value());
                }
                for (int j = 0; j < running; j++) run.put(j, commands.get(j).commandBuffer());
                VkTimelineSemaphoreSubmitInfo values = VkTimelineSemaphoreSubmitInfo.calloc(stack).sType$Default().waitSemaphoreValueCount(waiting).pWaitSemaphoreValues(waitFor)
                        .signalSemaphoreValueCount(signalling).pSignalSemaphoreValues(signalTo);
                old.get(i).sType$Default().pNext(values).waitSemaphoreCount(waiting).pWaitSemaphores(wait).pWaitDstStageMask(stages).pCommandBuffers(run).pSignalSemaphores(signal);
            }
            return VK12.vkQueueSubmit(queue, old, fence);
        }
    }
}
