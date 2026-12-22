package vantix.input;

import java.util.Set;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRPresentWait;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSubmitInfo;
import org.lwjgl.vulkan.VkTimelineSemaphoreSubmitInfo;

/**
 * For cards without a driver that helps. At most one frame waits for the graphics card, and the game pauses before it
 * looks at the mouse so that even that one has almost no wait. The pause is found by trying: while the card is still
 * busy when frames reach it, the next pause is a bit longer; once it ran out of work, a lot shorter. So the
 * FPS stay what they were, and a card that is never busy gets no pause at all.
 *
 * <p>With VSync, frames wait for the screen and not for the card, so there the game waits until the last one shows.
 */
final class QueuePacer extends Latency.Pacer {
    private static final long MOST = 50_000_000L, GIVE_UP = 100_000_000L;
    private static final int SURE = 4;

    private final long counter;
    private final Shown shown;
    /** The last two frames that went to the screen. */
    private volatile long last, before;
    private volatile long pause;
    /** How many frames in a row found the card still busy. */
    private volatile int busy;
    private volatile boolean on;
    private boolean vsync;

    // VSync: how many frames may wait for the screen, and what that did to the FPS
    private int queued = 1, frames, retryIn;
    private int backOff = 600;
    private long since, screen, worked, began;

    private QueuePacer(VkDevice device, Set<String> has, long counter) {
        super(device, has);
        this.counter = counter;
        shown = Shown.make(device, has);
    }

    static QueuePacer make(VkDevice device, Set<String> has) {
        long counter = Vk.counter(device);
        return counter == 0 ? null : new QueuePacer(device, has, counter);
    }

    @Override void swapchain(long swapchain, int presentMode, MemoryStack stack) {
        last = before = 0;
        pause = 0;
        vsync = presentMode == KHRSurface.VK_PRESENT_MODE_FIFO_KHR || presentMode == KHRSurface.VK_PRESENT_MODE_FIFO_RELAXED_KHR;
        queued = 1;
        frames = 0;
        retryIn = 0;
        screen = 0;
        super.swapchain(swapchain, presentMode, stack);
    }

    @Override void frame(long id, int fpsLimit, boolean presented, boolean wanted) {
        on = wanted;
        if (!wanted || swapchain == 0 || !presented) return;
        long l = last, b = before;
        if (b != 0 && busy > SURE) Vk.await(device, counter, b, GIVE_UP);
        long nanos = pause;
        if (l != 0 && nanos > 0) Vk.await(device, counter, l, nanos);
        if (vsync && shown != null) waitForScreen(queued == 0 ? l : b);
    }

    private void waitForScreen(long id) {
        if (id != 0) shown.await(swapchain, id);
        long now = System.nanoTime();
        began = now;
        if (since == 0) since = now;
        if (++frames < 60) return;
        long each = (now - since) / frames, work = worked / frames;
        since = now;
        frames = 0;
        worked = 0;
        if (queued == 1) {
            screen = screen == 0 ? each : Math.min(screen, each);
            // a frame that takes most of the time between two pictures can't be made after the first one shows
            if ((retryIn -= 60) <= 0 && work < each * 7 / 10) queued = 0;
        } else if (each > screen * 23 / 20) {
            queued = 1;
            retryIn = backOff;
            backOff = Math.min(backOff * 2, 20_000);
        }
    }

    @Override void presenting(long id, VkQueue queue, VkPresentInfoKHR info, MemoryStack stack) {
        long l = last;
        if (began != 0) worked += System.nanoTime() - began;
        if (on && l != 0) {
            long p = pause;
            if (Vk.value(device, counter) >= l) {
                busy = 0;
                pause = Math.max(0, p - p / 3 - 200_000);
            } else if (++busy > SURE) {
                pause = Math.min(MOST, p + p / 24 + 30_000);
            }
        }
        VkTimelineSemaphoreSubmitInfo value = VkTimelineSemaphoreSubmitInfo.calloc(stack).sType$Default().signalSemaphoreValueCount(1).pSignalSemaphoreValues(stack.longs(id));
        VkSubmitInfo done = VkSubmitInfo.calloc(stack).sType$Default().pNext(value.address()).pSignalSemaphores(stack.longs(counter));
        if (VK10.vkQueueSubmit(queue, done, 0L) == VK10.VK_SUCCESS) {
            before = l;
            last = id;
        }
        if (shown != null) shown.name(info, id, stack);
    }

    /** Tells when a frame is on the screen. */
    abstract static class Shown {
        static Shown make(VkDevice device, Set<String> has) {
            if (has.contains(KHRPresentWait.VK_KHR_PRESENT_WAIT_EXTENSION_NAME)) return new Waits(device);
            return has.contains(PastFrames.EXTENSION) ? new PastFrames(device) : null;
        }

        abstract void name(VkPresentInfoKHR info, long id, MemoryStack stack);

        abstract void await(long swapchain, long id);
    }

    private static final class Waits extends Shown {
        private final VkDevice device;

        Waits(VkDevice device) { this.device = device; }

        @Override void name(VkPresentInfoKHR info, long id, MemoryStack stack) { Vk.presentId(info, id, stack); }

        @Override void await(long swapchain, long id) { KHRPresentWait.vkWaitForPresentKHR(device, swapchain, id, GIVE_UP); }
    }
}
