package vantix.input;

import java.nio.IntBuffer;
import java.util.concurrent.locks.LockSupport;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.GOOGLEDisplayTiming;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPastPresentationTimingGOOGLE;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkPresentTimeGOOGLE;
import org.lwjgl.vulkan.VkPresentTimesInfoGOOGLE;

/** Macs can't wait for a frame to show, but they do list the ones that did. */
final class PastFrames extends QueuePacer.Shown {
    static final String EXTENSION = GOOGLEDisplayTiming.VK_GOOGLE_DISPLAY_TIMING_EXTENSION_NAME;
    private static final long LONGEST = 50_000_000L;

    private final VkDevice device;
    private long of, seen;
    /** Frames to leave alone after the list stayed empty, as it does while the window is covered. */
    private int skip;

    PastFrames(VkDevice device) { this.device = device; }

    @Override void name(VkPresentInfoKHR info, long id, MemoryStack stack) {
        VkPresentTimeGOOGLE.Buffer time = VkPresentTimeGOOGLE.calloc(1, stack);
        time.get(0).presentID((int) id);
        VkPresentTimesInfoGOOGLE times = VkPresentTimesInfoGOOGLE.calloc(stack).sType$Default().swapchainCount(1).pTimes(time);
        Vk.chain(info.address(), times.address());
    }

    @Override void await(long swapchain, long id) {
        if (swapchain != of) {
            of = swapchain;
            seen = 0;
        }
        if (skip > 0) {
            skip--;
            return;
        }
        long start = System.nanoTime();
        while (read(swapchain) < id) {
            if (System.nanoTime() - start > LONGEST) {
                skip = 120;
                return;
            }
            LockSupport.parkNanos(100_000);
        }
    }

    private long read(long swapchain) {
        if (swapchain == 0) return Long.MAX_VALUE;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer count = stack.ints(16);
            VkPastPresentationTimingGOOGLE.Buffer past = VkPastPresentationTimingGOOGLE.calloc(16, stack);
            if (GOOGLEDisplayTiming.vkGetPastPresentationTimingGOOGLE(device, swapchain, count, past) >= 0)
                for (int i = 0; i < count.get(0); i++) seen = Math.max(seen, Integer.toUnsignedLong(past.get(i).presentID()));
        }
        return seen;
    }
}
