package vantix.draw;

import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;

/**
 * Brings the corners of mobs, items and particles to the graphics card while the game goes on with the picture. Whatever
 * isn't there yet when the picture is sent off, the game carries itself.
 */
public final class Carry {
    /** With less than this, waking someone up takes longer than the work. */
    public static final int WORTH = 1 << 16;
    public static final boolean HELP = Runtime.getRuntime().availableProcessors() > 2;

    private static final int PIECE = 1 << 16;
    private static final ConcurrentLinkedQueue<Carry> WAITING = new ConcurrentLinkedQueue<>();
    /** Only touched by the game's own thread. */
    private static final List<Carry> OPEN = new ArrayList<>();
    private static Thread helper;
    private static volatile boolean asleep;

    private long[] from = new long[32], to = new long[32], size = new long[32];
    private int count;
    private Runnable after;

    /** The round in the upper half, so that a helper that comes too late can't take from the next one, and the pieces that nobody took yet in the lower. */
    private final AtomicLong open = new AtomicLong();
    private final AtomicInteger left = new AtomicInteger();

    public void add(long source, long target, long bytes) {
        for (long at = 0; at < bytes; at += PIECE) {
            if (count == from.length) {
                from = Arrays.copyOf(from, count * 2);
                to = Arrays.copyOf(to, count * 2);
                size = Arrays.copyOf(size, count * 2);
            }
            from[count] = source + at;
            to[count] = target + at;
            size[count++] = Math.min(PIECE, bytes - at);
        }
    }

    /** Lets the helper begin. What comes after is run by {@link #finish}. */
    public void send(Runnable then) {
        after = then;
        left.set(count);
        open.set((open.get() >>> 32) + 1 << 32 | count);
        OPEN.add(this);
        if (helper == null) {
            helper = new Thread(Carry::help, "Vantix Carry");
            helper.setDaemon(true);
            helper.start();
        }
        WAITING.add(this);
        if (asleep) LockSupport.unpark(helper);
    }

    public void finish() {
        if (after == null) return;
        work();
        while (left.get() != 0) Thread.onSpinWait();
        count = 0;
        OPEN.remove(this);
        Runnable then = after;
        after = null;
        then.run();
    }

    public static void finishAll() {
        while (!OPEN.isEmpty()) OPEN.getLast().finish();
    }

    private void work() {
        for (long now; (int) (now = open.get()) != 0; ) {
            if (!open.compareAndSet(now, now - 1)) continue;
            int i = (int) now - 1;
            MemoryUtil.memCopy(from[i], to[i], size[i]);
            left.decrementAndGet();
        }
    }

    private static void help() {
        while (true) {
            Carry next = WAITING.poll();
            if (next != null) {
                next.work();
                continue;
            }
            asleep = true;
            if (WAITING.isEmpty()) LockSupport.park();
            asleep = false;
        }
    }
}
