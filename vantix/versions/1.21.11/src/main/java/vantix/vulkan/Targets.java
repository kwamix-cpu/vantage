package vantix.vulkan;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkAttachmentDescription;
import org.lwjgl.vulkan.VkAttachmentReference;
import org.lwjgl.vulkan.VkFramebufferCreateInfo;
import org.lwjgl.vulkan.VkRenderPassCreateInfo;
import org.lwjgl.vulkan.VkSubpassDependency;
import org.lwjgl.vulkan.VkSubpassDescription;

import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What's drawn to: a picture, mostly with how far away everything in it is. */
final class Targets {
    private static final int COLOR = VK10.VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT,
            DEPTH = VK10.VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT | VK10.VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT;

    private final Card card;
    private final Work work;
    /** Ways to draw to something. Those that only differ in what's there before go with the same pipelines. */
    private final Map<Way, Long> ways = new HashMap<>();
    private final List<Pair> pairs = new ArrayList<>();

    record Way(int color, int depth, boolean newColor, boolean newDepth, boolean colorBoth, boolean depthBoth) {}

    private record Pair(View color, View depth, long handle) {}

    Targets(Card card, Work work) {
        this.card = card;
        this.work = work;
    }

    long way(View color, View depth, boolean newColor, boolean newDepth) {
        return way(new Way(color.of.kind, depth == null ? 0 : depth.of.kind, newColor, newDepth, color.of.both, depth != null && depth.of.both));
    }

    /** One that pipelines for these kinds of pictures can be made with. */
    long way(int color, int depth) { return way(new Way(color, depth, false, false, false, false)); }

    private synchronized long way(Way w) {
        Long is = ways.get(w);
        if (is == null) ways.put(w, is = make(w));
        return is;
    }

    private long make(Way w) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int n = w.depth == 0 ? 1 : 2;
            VkAttachmentDescription.Buffer to = VkAttachmentDescription.calloc(n, stack);
            int colorLayout = w.colorBoth ? VK10.VK_IMAGE_LAYOUT_GENERAL : VK10.VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL;
            int depthLayout = w.depthBoth ? VK10.VK_IMAGE_LAYOUT_GENERAL : VK10.VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL;
            about(to.get(0), w.color, w.newColor, colorLayout);
            if (n == 2) about(to.get(1), w.depth, w.newDepth, depthLayout);
            VkSubpassDescription.Buffer one = VkSubpassDescription.calloc(1, stack).pipelineBindPoint(VK10.VK_PIPELINE_BIND_POINT_GRAPHICS)
                    .colorAttachmentCount(1).pColorAttachments(VkAttachmentReference.calloc(1, stack).attachment(0).layout(colorLayout));
            if (n == 2) one.pDepthStencilAttachment(VkAttachmentReference.calloc(stack).attachment(1).layout(depthLayout));
            // after what was drawn to the same before
            int stages = n == 2 ? COLOR | DEPTH : COLOR;
            int uses = VK10.VK_ACCESS_COLOR_ATTACHMENT_READ_BIT | VK10.VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT;
            if (n == 2) uses |= VK10.VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT | VK10.VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT;
            VkSubpassDependency.Buffer then = VkSubpassDependency.calloc(1, stack).srcSubpass(VK10.VK_SUBPASS_EXTERNAL).dstSubpass(0)
                    .srcStageMask(stages).dstStageMask(stages).srcAccessMask(uses).dstAccessMask(uses);
            LongBuffer out = stack.mallocLong(1);
            Answer.check(VK10.vkCreateRenderPass(card.device, VkRenderPassCreateInfo.calloc(stack).sType$Default().pAttachments(to).pSubpasses(one).pDependencies(then), null, out), "A way to draw");
            return out.get(0);
        }
    }

    private static void about(VkAttachmentDescription a, int kind, boolean fresh, int layout) {
        a.format(kind).samples(VK10.VK_SAMPLE_COUNT_1_BIT).loadOp(fresh ? VK10.VK_ATTACHMENT_LOAD_OP_CLEAR : VK10.VK_ATTACHMENT_LOAD_OP_LOAD).storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE)
                .stencilLoadOp(VK10.VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK10.VK_ATTACHMENT_STORE_OP_DONT_CARE)
                .initialLayout(layout).finalLayout(layout);
    }

    long pair(View color, View depth) {
        for (int i = pairs.size() - 1; i >= 0; i--) {
            Pair p = pairs.get(i);
            if (p.color == color && p.depth == depth) return p.handle;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer to = depth == null ? stack.longs(color.target()) : stack.longs(color.target(), depth.target()), out = stack.mallocLong(1);
            Answer.check(VK10.vkCreateFramebuffer(card.device, VkFramebufferCreateInfo.calloc(stack).sType$Default().renderPass(way(color.of.kind, depth == null ? 0 : depth.of.kind))
                    .pAttachments(to).width(width(color, depth)).height(height(color, depth)).layers(1), null, out), "Something to draw to");
            pairs.add(new Pair(color, depth, out.get(0)));
            return out.get(0);
        }
    }

    // only what both have can be drawn to
    static int width(View color, View depth) { return depth == null ? color.getWidth(0) : Math.min(color.getWidth(0), depth.getWidth(0)); }

    static int height(View color, View depth) { return depth == null ? color.getHeight(0) : Math.min(color.getHeight(0), depth.getHeight(0)); }

    void forget(View v) {
        pairs.removeIf(p -> {
            if (p.color != v && p.depth != v) return false;
            work.after(() -> VK10.vkDestroyFramebuffer(card.device, p.handle, null));
            return true;
        });
    }

    void close() {
        for (Pair p : pairs) VK10.vkDestroyFramebuffer(card.device, p.handle, null);
        for (long w : ways.values()) VK10.vkDestroyRenderPass(card.device, w, null);
    }
}
