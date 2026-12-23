package vantix.vulkan;

import com.mojang.blaze3d.systems.GpuQuery;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkQueryPoolCreateInfo;

import java.nio.LongBuffer;
import java.util.OptionalLong;

/** How long the graphics card works on something. */
final class Timer implements GpuQuery {
    private final Card card;
    private final Work work;
    private long pool, ended = Long.MAX_VALUE;
    private OptionalLong result = OptionalLong.empty();

    Timer(Card card, Work work) {
        this.card = card;
        this.work = work;
        if (!card.timer) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer out = stack.mallocLong(1);
            Answer.check(VK10.vkCreateQueryPool(card.device, VkQueryPoolCreateInfo.calloc(stack).sType$Default().queryType(VK10.VK_QUERY_TYPE_TIMESTAMP).queryCount(2), null, out), "A timer");
            pool = out.get(0);
        }
        // in the first part, where nothing is drawn yet
        VK10.vkCmdResetQueryPool(work.first(), pool, 0, 2);
        VK10.vkCmdWriteTimestamp(work.main(), VK10.VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, pool, 0);
    }

    void end() {
        if (pool != 0) VK10.vkCmdWriteTimestamp(work.main(), VK10.VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, pool, 1);
        ended = work.now;
    }

    @Override public OptionalLong getValue() {
        if (result.isPresent() || ended == Long.MAX_VALUE) return result;
        if (pool == 0) return result = OptionalLong.of(1);
        if (!work.until(ended, 0)) return result;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer two = stack.callocLong(2);
            if (VK10.vkGetQueryPoolResults(card.device, pool, 0, 2, two, 8, VK10.VK_QUERY_RESULT_64_BIT) != VK10.VK_SUCCESS) return result;
            // 0 would mean that it isn't known yet
            return result = OptionalLong.of(Math.max(1, (long) ((two.get(1) - two.get(0)) * (double) card.tick)));
        }
    }

    @Override public void close() {
        long old = pool;
        if (old != 0) work.after(() -> VK10.vkDestroyQueryPool(card.device, old, null));
        pool = 0;
    }
}
