package vantix.input;

import java.util.Set;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSubmitInfo2;
import vantix.config.Prefs;

/**
 * Keeps finished frames from queuing up while the game uses Vulkan, so what's on the screen is newer than it would be.
 * Each frame waits as late as it can before it looks at the mouse and keyboard. NVIDIA's and AMD's drivers can say
 * how long that is; for every other card {@link QueuePacer} works it out.
 */
public final class Latency {
    private Latency() {}

    private static volatile Pacer pacer;
    /** The frame the game is making. */
    private static long frame;
    /** The frame the engine's own thread is putting on the screen, and that thread. */
    private static long handedOver, onThread;
    private static volatile Thread presenter;
    private static volatile boolean presented;
    /** The last frame that went to the screen, or to that thread. */
    private static long sent;
    /** The engine got a frame, but may still give it back to the game's thread. */
    private static boolean numbered;

    static void start(Pacer p) { pacer = p; }

    /** Before the game looks at the mouse and keyboard. */
    public static void frame(int fpsLimit) {
        Pacer p = pacer;
        if (p == null) return;
        frame++;
        numbered = false;
        boolean last = presented;
        presented = false;
        p.frame(frame, fpsLimit, last, Prefs.Performance.LOW_DELAY.get());
    }

    /** The game is done with the world's changes and starts to draw. */
    public static void drawing() {
        Pacer p = pacer;
        if (p != null) p.drawing(frame);
    }

    /** True when the wait before the frame already keeps to the FPS limit, so the game's own would only add delay. */
    public static boolean keepsLimit() {
        Pacer p = pacer;
        return p != null && presented && p.keepsLimit();
    }

    public static void swapchain(VkDevice device, long swapchain, int presentMode, MemoryStack stack) {
        Pacer p = pacer;
        if (p != null && p.device.address() == device.address()) p.swapchain(swapchain, presentMode, stack);
    }

    public static void noSwapchain() {
        Pacer p = pacer;
        if (p != null) p.swapchain = 0;
        presented = false;
    }

    public static void submit(VkSubmitInfo2.Buffer submits, MemoryStack stack) {
        Pacer p = pacer;
        if (p != null && p.swapchain != 0) p.submit(current(), submits, stack);
    }

    public static void presenting(VkQueue queue, VkPresentInfoKHR info, MemoryStack stack) {
        Pacer p = pacer;
        if (p == null || p.swapchain == 0) return;
        if (Thread.currentThread() != presenter) {
            if (!numbered) number();
            numbered = false;
        }
        p.presenting(current(), queue, info, stack);
        presented = true;
    }

    public static void presented(MemoryStack stack) {
        Pacer p = pacer;
        if (p != null && p.swapchain != 0) p.presented(current(), stack);
    }

    /** The frame goes to the engine's own thread, while the game starts on the next one. */
    public static void handOver() {
        number();
        numbered = true;
        handedOver = frame;
        presented = true;
    }

    /** On that thread, before it submits the frame it was given. */
    public static void takeOver() {
        onThread = handedOver;
        presenter = Thread.currentThread();
    }

    /** The number of the picture that goes to {@link vantix.vk.Show}'s thread, or a part of it. */
    public static long give() {
        if (!numbered) number();
        numbered = true;
        return frame;
    }

    /** That thread also puts it on the screen. */
    public static long show() {
        long picture = give();
        numbered = false;
        presented = true;
        return picture;
    }

    /** On that thread, before it does something for the picture. */
    public static void take(long picture) {
        onThread = picture;
        presenter = Thread.currentThread();
    }

    /** The loading screen draws many frames without a look at the mouse, and each needs its own number. */
    private static void number() {
        if (frame <= sent) frame = sent + 1;
        sent = frame;
    }

    private static long current() { return Thread.currentThread() == presenter ? onThread : frame; }

    /** One way to wait. All of it is off while the game has no picture to put on the screen. */
    abstract static class Pacer {
        final VkDevice device;
        final Set<String> has;
        volatile long swapchain;

        Pacer(VkDevice device, Set<String> has) {
            this.device = device;
            this.has = has;
        }

        void swapchain(long swapchain, int presentMode, MemoryStack stack) { this.swapchain = swapchain; }

        abstract void frame(long id, int fpsLimit, boolean presented, boolean on);

        void drawing(long id) {}

        boolean keepsLimit() { return false; }

        void submit(long id, VkSubmitInfo2.Buffer submits, MemoryStack stack) {}

        void presenting(long id, VkQueue queue, VkPresentInfoKHR info, MemoryStack stack) {}

        void presented(long id, MemoryStack stack) {}
    }
}
