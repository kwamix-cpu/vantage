package vantix.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanQueue;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.system.Platform;
import vantix.input.Latency;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

/**
 * Without a limit on the pictures a second, handing a picture to the driver and putting it on the screen is a good part of
 * each one. Another thread does it here, while the game is already at the next picture. The game then asks for a place on
 * the screen when it needs it, and not at the start. {@link Trial} looks if it helps.
 */
public final class Show {
    private Show() {}

    /** A window that Vulkan draws to. */
    public interface Screen {
        /** Lets go of the screen, until the window is back. */
        void vantix$release();
    }

    private static final boolean CAN = Runtime.getRuntime().availableProcessors() > 2 && !Boolean.getBoolean("vantix.vulkan.oneThread")
            && !(Platform.get() == Platform.MACOSX && FabricLoader.getInstance().isModLoaded("slipstream"));
    private static final Trial TRIAL = new Trial();
    private static final ConcurrentLinkedQueue<Runnable> WAITING = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger LEFT = new AtomicInteger();
    private static Thread thread;
    private static volatile boolean asleep;
    private static volatile Throwable failed;
    private static boolean free;

    /** The window was set up, with a limit from the screen or without. */
    public static void limit(boolean none) {
        if (none) TRIAL.again();
        free = none;
    }

    /** Whether the other thread does it right now. */
    public static boolean away() { return CAN && free && TRIAL.on(); }

    public static boolean busy() { return LEFT.get() != 0; }

    public static void frame() { if (CAN && free) TRIAL.frame(System.nanoTime()); }

    public static void send(VulkanQueue.Submission commands) {
        long picture = Latency.give();
        send(() -> {
            Latency.take(picture);
            commands.close();
        });
    }

    public static void send(Runnable what) {
        rethrow();
        if (thread == null) {
            thread = new Thread(Show::work, "Vantix Show");
            thread.setDaemon(true);
            thread.setPriority(Thread.MAX_PRIORITY);
            thread.start();
        }
        LEFT.incrementAndGet();
        WAITING.add(what);
        if (asleep) LockSupport.unpark(thread);
    }

    /** Vulkan wants only one thread at a time at its queue and at the screen. */
    public static void settle() {
        if (Thread.currentThread() == thread) return;
        for (int i = 0; LEFT.get() != 0; i++) {
            if (i < 2000) Thread.onSpinWait();
            else LockSupport.parkNanos(50_000L);
        }
        rethrow();
    }

    private static void rethrow() {
        Throwable was = failed;
        if (was == null || LEFT.get() != 0) return;
        failed = null;
        throw new IllegalStateException("Couldn't show a picture", was);
    }

    private static void work() {
        while (true) {
            Runnable next = WAITING.poll();
            for (int i = 0; next == null && i < 500; i++) {
                Thread.onSpinWait();
                next = WAITING.poll();
            }
            if (next == null) {
                asleep = true;
                if (WAITING.isEmpty()) LockSupport.park();
                asleep = false;
                continue;
            }
            try {
                if (failed == null) next.run();
            } catch (Throwable e) {
                failed = e;
            } finally {
                LEFT.decrementAndGet();
            }
        }
    }
}
