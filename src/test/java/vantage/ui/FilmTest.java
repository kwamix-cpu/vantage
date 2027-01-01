package vantage.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FilmTest {
    @TempDir Path dir;

    private Path mp4() throws Exception {
        Path f = dir.resolve("film.mp4");
        try (var in = getClass().getResourceAsStream("/film.mp4")) { Files.copy(in, f); }
        return f;
    }

    private static int[] paint(Film.Source s, Film.Shot shot) {
        int[] px = new int[s.w() * s.h()];
        shot.paint(px);
        return px;
    }

    /** Every frame is a little brighter than the one before, but the file has them in another order. */
    @Test void mp4InOrderTwice() throws Exception {
        try (var s = new FilmMp4(mp4())) {
            assertEquals(64, s.w());
            assertEquals(48, s.h());
            for (int round = 0; round < 2; round++) {
                for (int n = 0; n < 20; n++) {
                    var shot = s.next();
                    assertNotNull(shot, "frame " + n);
                    assertEquals(n * 40_000L, shot.at());
                    int[] px = paint(s, shot);
                    double y = (40 + 8 * n - 16) * 1.164, r = y + 1.596 * 32, b = y - 2.017 * 28;
                    for (int at : new int[]{0, 64 * 24 + 31, 64 * 48 - 1}) {
                        assertEquals(Math.min(255, r), px[at] & 255, 4, "red of frame " + n);
                        assertEquals(Math.max(0, b), px[at] >> 16 & 255, 4, "blue of frame " + n);
                        assertEquals(255, px[at] >>> 24);
                    }
                }
                assertNull(s.next());
                assertEquals(800_000, s.length());
                s.rewind();
            }
        }
    }

    /** On a slow computer frames are left out, the rest stays right. */
    @Test void mp4Hurry() throws Exception {
        try (var s = new FilmMp4(mp4())) {
            s.hurry();
            List<Long> at = new ArrayList<>();
            for (Film.Shot shot; (shot = s.next()) != null; ) {
                int n = (int) (shot.at() / 40_000);
                assertEquals(Math.min(255, (40 + 8 * n - 16) * 1.164 + 1.596 * 32), paint(s, shot)[100] & 255, 4);
                at.add(shot.at());
            }
            assertTrue(at.size() > 4 && at.size() < 20, "" + at);
            assertEquals(at.stream().sorted().toList(), at);
        }
    }

    @Test void gif() throws Exception {
        Path f = dir.resolve("a.gif");
        var w = javax.imageio.ImageIO.getImageWritersByFormatName("gif").next();
        try (var out = javax.imageio.ImageIO.createImageOutputStream(f.toFile())) {
            w.setOutput(out);
            w.prepareWriteSequence(null);
            for (Color c : new Color[]{Color.RED, Color.GREEN, Color.BLUE}) {
                var img = new BufferedImage(20, 10, BufferedImage.TYPE_INT_RGB);
                var g = img.createGraphics();
                g.setColor(c);
                g.fillRect(0, 0, 20, 10);
                g.dispose();
                w.writeToSequence(new javax.imageio.IIOImage(img, null, null), null);
            }
            w.endWriteSequence();
        }
        assertTrue(FilmGif.is(f));
        try (var s = new FilmGif(f)) {
            assertEquals(3, s.frames());
            for (int round = 0; round < 2; round++) {
                for (int want : new int[]{0xFF0000FF, 0xFF00FF00, 0xFFFF0000}) assertEquals(want, paint(s, s.next())[105]);
                assertNull(s.next());
                assertEquals(300_000, s.length());
                s.rewind();
            }
        }
    }

    @Test void notAVideo() throws Exception {
        Path f = Files.writeString(dir.resolve("a.mp4"), "this is no video at all, whatever its name says");
        assertThrows(IllegalArgumentException.class, () -> Film.open(f));
    }

    /** Fits the screen exactly, keeps flat areas flat and doesn't put bright lines beside edges. */
    @Test void fit() {
        int w = 40, h = 40;
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) px[i] = i % w < 20 ? 0x202020 : 0xC0C0C0;
        for (int[] to : new int[][]{{192, 108}, {16, 9}, {40, 40}}) {
            int[] out = Fit.cover(px, w, h, to[0], to[1]);
            assertEquals(to[0] * to[1], out.length);
            assertEquals(0x202020, out[to[0] * (to[1] / 2)] & 0xFFFFFF);
            assertEquals(0xC0C0C0, out[to[0] * (to[1] / 2) + to[0] - 1] & 0xFFFFFF);
            for (int p : out) assertTrue((p & 255) >= 0x20 - 24 && (p & 255) <= 0xC0 + 24, Integer.toHexString(p));
        }
    }
}
