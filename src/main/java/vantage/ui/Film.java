package vantage.ui;

import com.mojang.blaze3d.platform.NativeImage;
import org.lwjgl.system.MemoryUtil;
import vantage.Vantage;
import vantage.compat.Gfx;

import java.nio.file.Path;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Plays a GIF or an MP4 behind the main menu, over and over and without sound (2.0.2). It's read a few frames ahead on a thread of its
 * own, so the menu only has to put a finished one on the screen. When nobody looks, those few fill up and the thread waits.
 */
final class Film {
    /** Where the frames come from. One thread at a time, except {@link Shot#paint}. */
    interface Source extends AutoCloseable {
        int w();
        int h();
        /** The next frame in the order they're shown, or null after the last one. */
        Shot next() throws Exception;
        /** From the start again. */
        void rewind() throws Exception;
        /** How long it all takes, in microseconds. Known once the last frame has been. */
        long length();
        /** This computer can't keep up: leave out what can be left out. */
        default void hurry() {}
        @Override void close();
    }

    /** One frame, shown this many microseconds after the first. */
    interface Shot {
        long at();
        /** Writes it as RGBA bytes, one int each. Once, on any thread. */
        void paint(int[] to);
    }

    private record Ready(long at, CompletableFuture<NativeImage> img) {}

    private static final int AHEAD = 4;
    /** Behind by more than this, it goes on from where it is instead of jumping. */
    private static final long LATE = 100_000;

    private final String texture;
    private final ArrayBlockingQueue<Ready> ahead = new ArrayBlockingQueue<>(AHEAD);
    private volatile boolean closed, slow;
    private SceneArt.Pic pic;
    private long start, asked;
    private int late;

    Film(Path file, String texture) {
        this.texture = texture;
        Thread t = new Thread(() -> run(file), "Overglow background");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        t.start();
    }

    /** Whatever can read this file. Throws with words for the person when nothing can. */
    static Source open(Path file) throws Exception {
        if (FilmGif.is(file)) return new FilmGif(file);
        String why = "Overglow can't play that video. Save it as an MP4 with H.264.";
        try {
            return new FilmMp4(file);
        } catch (IllegalArgumentException e) {
            why = e.getMessage();
        } catch (Exception | LinkageError e) {
            Vantage.LOG.debug("{} isn't an MP4 for the built-in player", file, e);
        }
        if (FilmFfmpeg.there()) try {
            return new FilmFfmpeg(file);
        } catch (Exception | LinkageError e) {
            Vantage.LOG.debug("FFmpeg can't play {} either", file, e);
        }
        throw new IllegalArgumentException(why);
    }

    private void run(Path file) {
        try (Source src = open(file)) {
            long base = 0;
            int bad = 0, shown = 0;
            while (!closed) {
                if (slow) src.hurry();
                Shot s = src.next();
                if (s == null) {
                    if (shown == 0 && ++bad > 2) throw new IllegalStateException("nothing in it can be shown");
                    base += src.length();
                    src.rewind();
                    shown = 0;
                    continue;
                }
                shown++;
                int w = src.w(), h = src.h();
                Ready r = new Ready(base + s.at(), CompletableFuture.supplyAsync(() -> image(s, w, h)));
                try {
                    while (!closed && !ahead.offer(r, 1, TimeUnit.SECONDS)) {}
                } catch (InterruptedException e) {
                    r.img.thenAccept(NativeImage::close);
                    return;
                }
                if (closed) empty();   // it may have gone in after close() emptied it
            }
        } catch (InterruptedException e) {
            // closed
        } catch (Exception | LinkageError | OutOfMemoryError e) {
            if (!closed) Vantage.LOG.warn("The main menu's background stopped playing", e);
        }
    }

    private static final ThreadLocal<java.lang.ref.SoftReference<int[]>> PIXELS = new ThreadLocal<>();

    private static NativeImage image(Shot s, int w, int h) {
        var kept = PIXELS.get();
        int[] px = kept == null ? null : kept.get();
        if (px == null || px.length != w * h) PIXELS.set(new java.lang.ref.SoftReference<>(px = new int[w * h]));
        s.paint(px);
        return image(px, w, h);
    }

    /** RGBA bytes, one int each, as a picture for the graphics card. */
    static NativeImage image(int[] px, int w, int h) {
        NativeImage img = new NativeImage(w, h, false);
        MemoryUtil.memIntBuffer(img.getPointer(), w * h).put(px);
        return img;
    }

    /** What to show now, or null while there's nothing yet. Render thread. */
    SceneArt.Pic now() {
        long now = System.nanoTime() / 1000;
        boolean back = now - asked > 500_000;   // it wasn't on the screen for a moment: that isn't being slow
        asked = now;
        NativeImage show = null;
        for (Ready r; (r = ahead.peek()) != null && r.img.isDone(); ) {
            if (r.img.isCompletedExceptionally()) { ahead.poll(); continue; }
            if (start == 0) start = now - r.at;
            long behind = now - start - r.at;
            if (behind < 0) break;
            if (behind > LATE) {
                start += behind;
                if (!back && ++late > 8) slow = true;
            }
            ahead.poll();
            if (show != null) show.close();
            show = r.img.join();
        }
        if (show != null) pic = new SceneArt.Pic(Gfx.smooth(texture, new NativeImage[]{show}), show.getWidth(), show.getHeight());
        return pic;
    }

    /** Nobody has asked for it in this long. */
    boolean unseen(long ms) { return System.nanoTime() / 1000 - asked > ms * 1000; }

    /** Stops it. What it showed last stays on the graphics card. */
    void close() {
        closed = true;
        empty();
    }

    private void empty() {
        for (Ready r; (r = ahead.poll()) != null; ) r.img.thenAccept(NativeImage::close);
    }
}
