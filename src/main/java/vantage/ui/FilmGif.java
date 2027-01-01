package vantage.ui;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadataNode;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** The frames of a GIF, put together one at a time as they're shown, in the size it was made. */
final class FilmGif implements Film.Source {
    /** What shows through a see-through GIF, as RGBA bytes. */
    private static final int BEHIND = 0xFF1C110A;

    private final ImageReader reader;
    private final int w, h, frames;
    private int[] canvas, before;
    private int at, gone, gx, gy, gw, gh;   // what the last frame leaves behind, and where it was
    private long time;

    static boolean is(Path file) throws java.io.IOException {
        try (var in = Files.newInputStream(file)) {
            byte[] b = in.readNBytes(4);
            return b.length == 4 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8';
        }
    }

    FilmGif(Path file) throws Exception {
        reader = ImageIO.getImageReadersByFormatName("gif").next();
        reader.setInput(ImageIO.createImageInputStream(new ByteArrayInputStream(Files.readAllBytes(file))));
        var screen = child((IIOMetadataNode) reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0"), "LogicalScreenDescriptor");
        int sw = screen == null ? 0 : number(screen, "logicalScreenWidth"), sh = screen == null ? 0 : number(screen, "logicalScreenHeight");
        w = sw > 0 ? sw : reader.getWidth(0);
        h = sh > 0 ? sh : reader.getHeight(0);
        frames = reader.getNumImages(true);
        if ((long) w * h > 3840L * 2160) throw new IllegalArgumentException("That GIF is too big. Use one up to 3840 x 2160.");
        rewind();
    }

    int frames() { return frames; }

    @Override public int w() { return w; }

    @Override public int h() { return h; }

    @Override public Film.Shot next() throws Exception {
        while (at < frames) {
            int i = at++, delay = 100, leaves = 0, x = 0, y = 0;
            BufferedImage img;
            try {
                var tree = (IIOMetadataNode) reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                var place = child(tree, "ImageDescriptor");
                var control = child(tree, "GraphicControlExtension");
                if (place != null) { x = number(place, "imageLeftPosition"); y = number(place, "imageTopPosition"); }
                if (control != null) {
                    int d = number(control, "delayTime");
                    delay = d <= 1 ? 100 : d * 10;   // as browsers do
                    leaves = switch (control.getAttribute("disposalMethod")) { case "restoreToBackgroundColor" -> 2; case "restoreToPrevious" -> 3; default -> 0; };
                }
                img = reader.read(i);
            } catch (Exception e) {
                if (i == 0) throw e;
                continue;   // a broken frame: the one before stays up
            }
            if (gone == 2) for (int r = Math.max(0, gy); r < Math.min(h, gy + gh); r++) Arrays.fill(canvas, r * w + Math.min(w, gx), r * w + Math.min(w, gx + gw), BEHIND);
            else if (gone == 3 && before != null) System.arraycopy(before, 0, canvas, 0, canvas.length);
            if (leaves == 3) before = canvas.clone();
            gone = leaves;
            gx = x;
            gy = y;
            gw = img.getWidth();
            gh = img.getHeight();
            int[] line = new int[gw];
            for (int r = 0; r < gh && y + r < h; r++) {
                img.getRGB(0, r, gw, 1, line, 0, gw);
                for (int c = 0; c < gw && x + c < w; c++) {
                    int p = line[c];
                    if (p >>> 24 > 127) canvas[(y + r) * w + x + c] = 0xFF000000 | (p & 0xFF) << 16 | p & 0xFF00 | p >> 16 & 0xFF;
                }
            }
            long shown = time;
            time += delay * 1000L;
            int[] now = canvas.clone();
            return new Film.Shot() {
                @Override public long at() { return shown; }
                @Override public void paint(int[] to) { System.arraycopy(now, 0, to, 0, now.length); }
            };
        }
        return null;
    }

    @Override public void rewind() {
        at = 0;
        time = 0;
        gone = 0;
        before = null;
        canvas = new int[w * h];
        Arrays.fill(canvas, BEHIND);
    }

    @Override public long length() { return time; }

    @Override public void close() { reader.dispose(); }

    private static IIOMetadataNode child(IIOMetadataNode of, String name) {
        for (var n = of.getFirstChild(); n != null; n = n.getNextSibling()) if (n.getNodeName().equals(name)) return (IIOMetadataNode) n;
        return null;
    }

    private static int number(IIOMetadataNode n, String key) { return Integer.parseInt(n.getAttribute(key)); }
}
