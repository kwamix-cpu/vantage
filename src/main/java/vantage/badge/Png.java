package vantage.badge;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/** Writes small PNG files: with a list of colours when there are at most 256, and without see-through when nothing is. */
final class Png {
    private Png() {}

    /** px: ARGB, row by row. */
    static byte[] write(int[] px, int w, int h) {
        Map<Integer, Integer> colors = new HashMap<>();
        boolean solid = true;
        for (int c : px) {
            if (c >>> 24 != 255) solid = false;
            if (colors.size() <= 256) colors.putIfAbsent(c >>> 24 == 0 ? 0 : c, colors.size());
        }
        boolean list = colors.size() <= 256;
        int size = list ? 1 : solid ? 3 : 4;
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(file)) {
            out.writeLong(0x89504E470D0A1A0AL);
            ByteArrayOutputStream part = new ByteArrayOutputStream();
            DataOutputStream p = new DataOutputStream(part);
            p.writeInt(w);
            p.writeInt(h);
            p.write(new byte[]{8, (byte) (list ? 3 : solid ? 2 : 6), 0, 0, 0});
            chunk(out, "IHDR", part);
            if (list) {
                byte[] rgb = new byte[colors.size() * 3], see = new byte[colors.size()];
                colors.forEach((c, i) -> { rgb[i * 3] = (byte) (c >> 16); rgb[i * 3 + 1] = (byte) (c >> 8); rgb[i * 3 + 2] = (byte) (int) c; see[i] = (byte) (c >>> 24); });
                p.write(rgb);
                chunk(out, "PLTE", part);
                if (!solid) { p.write(see); chunk(out, "tRNS", part); }
            }
            Deflater d = new Deflater(9);
            try (DeflaterOutputStream z = new DeflaterOutputStream(part, d)) {
                byte[] last = new byte[w * size], row = new byte[w * size];
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int c = px[y * w + x], i = x * size;
                        if (list) { row[i] = (byte) (int) colors.get(c >>> 24 == 0 ? 0 : c); continue; }
                        row[i] = (byte) (c >> 16);
                        row[i + 1] = (byte) (c >> 8);
                        row[i + 2] = (byte) c;
                        if (!solid) row[i + 3] = (byte) (c >>> 24);
                    }
                    byte[] best = null;
                    long least = Long.MAX_VALUE;
                    for (int f = 0; f < (list ? 1 : 5); f++) {   // whichever way of writing the row leaves the smallest numbers
                        byte[] t = filter(f, row, last, size);
                        long sum = 0;
                        for (int i = 1; i < t.length; i++) sum += Math.abs(t[i]);
                        if (sum < least) { least = sum; best = t; }
                    }
                    z.write(best);
                    byte[] s = last;
                    last = row;
                    row = s;
                }
            } finally {
                d.end();
            }
            chunk(out, "IDAT", part);
            chunk(out, "IEND", part);
        } catch (IOException e) {
            throw new IllegalStateException(e);   // it only writes to memory
        }
        return file.toByteArray();
    }

    private static byte[] filter(int f, byte[] row, byte[] up, int size) {
        byte[] t = new byte[row.length + 1];
        t[0] = (byte) f;
        for (int i = 0; i < row.length; i++) {
            int a = i < size ? 0 : row[i - size] & 255, b = up[i] & 255, c = i < size ? 0 : up[i - size] & 255;
            t[i + 1] = (byte) (row[i] - switch (f) { case 1 -> a; case 2 -> b; case 3 -> (a + b) / 2; case 4 -> paeth(a, b, c); default -> 0; });
        }
        return t;
    }

    private static int paeth(int a, int b, int c) {
        int p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
        return pa <= pb && pa <= pc ? a : pb <= pc ? b : c;
    }

    private static void chunk(DataOutputStream out, String name, ByteArrayOutputStream part) throws IOException {
        byte[] data = part.toByteArray(), id = name.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        part.reset();
        CRC32 crc = new CRC32();
        crc.update(id);
        crc.update(data);
        out.writeInt(data.length);
        out.write(id);
        out.write(data);
        out.writeInt((int) crc.getValue());
    }
}
