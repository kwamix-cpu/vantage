package vantage.ui;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.file.Path;

/**
 * The frames of a video the built-in player can't do (H.265, 4K, WebM), read by the FFmpeg that the Flashback mod brings along. Only when
 * that mod is there: Overglow doesn't carry FFmpeg itself, it would make the jar four times as big.
 */
final class FilmFfmpeg implements Film.Source {
    private static final int RGBA = 26;   // AV_PIX_FMT_RGBA
    private static Class<?> grabber;
    private static boolean looked;

    static synchronized boolean there() {
        if (!looked) {
            looked = true;
            try {
                grabber = Class.forName("org.bytedeco.javacv.FFmpegFrameGrabber", false, FilmFfmpeg.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                grabber = null;
            }
        }
        return grabber != null;
    }

    private final Object g;
    private final int w, h;
    private final double rate;
    private long first = -1, last;

    FilmFfmpeg(Path file) throws Exception {
        Object probe = start(file, 0, 0, false);
        int fw = (int) call(probe, "getImageWidth"), fh = (int) call(probe, "getImageHeight");
        double fps = ((Number) call(probe, "getVideoFrameRate")).doubleValue();
        rate = fps > 1 ? fps : 30;
        double k = Math.min(1, 2560.0 / Math.max(fw, fh));
        boolean fast = rate > 70;   // a recording at 240 FPS: half of it is more than enough
        if (fw < 2 || fh < 2) { end(probe); throw new IllegalArgumentException("There's no video in that file."); }
        if (k == 1 && !fast) g = probe;
        else {
            end(probe);
            g = start(file, (int) (fw * k) & ~1, (int) (fh * k) & ~1, fast);
        }
        w = (int) call(g, "getImageWidth");
        h = (int) call(g, "getImageHeight");
    }

    private static Object start(Path file, int w, int h, boolean fast) throws Exception {
        Object g = grabber.getConstructor(java.io.File.class).newInstance(file.toFile());
        try {
            grabber.getMethod("setPixelFormat", int.class).invoke(g, RGBA);
            if (w > 0) {
                grabber.getMethod("setImageWidth", int.class).invoke(g, w);
                grabber.getMethod("setImageHeight", int.class).invoke(g, h);
            }
            if (fast) grabber.getMethod("setVideoOption", String.class, String.class).invoke(g, "skip_frame", "noref");
            call(g, "start");
            return g;
        } catch (Exception | LinkageError e) {
            end(g);
            throw e;
        }
    }

    private static Object call(Object on, String name) throws Exception { return on.getClass().getMethod(name).invoke(on); }

    private static void end(Object g) {
        try {
            call(g, "close");
        } catch (Exception | LinkageError e) {
            vantage.Vantage.LOG.debug("couldn't close a video", e);
        }
    }

    @Override public int w() { return w; }

    @Override public int h() { return h; }

    @Override public Film.Shot next() throws Exception {
        while (true) {
            Object f = call(g, "grabImage");
            if (f == null) return null;
            long at = f.getClass().getField("timestamp").getLong(f);
            if (first < 0) first = at;
            at -= first;
            if (at > 0 && at - last < 15_000) continue;   // no more than 60 or so a second
            last = at;
            var img = (ByteBuffer) ((java.nio.Buffer[]) f.getClass().getField("image").get(f))[0];
            int stride = f.getClass().getField("imageStride").getInt(f) / 4;
            IntBuffer px = img.duplicate().order(ByteOrder.LITTLE_ENDIAN).position(0).asIntBuffer();
            int[] now = new int[w * h];   // it writes the next frame over this one
            for (int y = 0; y < h; y++) px.position(y * stride).get(now, y * w, w);
            long shown = at;
            return new Film.Shot() {
                @Override public long at() { return shown; }
                @Override public void paint(int[] to) { System.arraycopy(now, 0, to, 0, now.length); }
            };
        }
    }

    @Override public void rewind() throws Exception {
        first = -1;
        last = 0;
        call(g, "restart");
    }

    @Override public long length() { return last + Math.max(16_000, Math.round(1_000_000 / rate)); }

    @Override public void close() { end(g); }
}
