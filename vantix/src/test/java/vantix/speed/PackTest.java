package vantix.speed;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackTest {
    /** Bytes like the game sends: runs, repeats of what came before, few kinds of bytes, and noise. */
    private static byte[] data(Random r) {
        byte[] d = new byte[1 + r.nextInt(r.nextInt(8) == 0 ? 300_000 : 5_000)];
        for (int i = 0; i < d.length; ) {
            int n = Math.min(d.length - i, 1 + r.nextInt(r.nextInt(4) == 0 ? 2_000 : 40)), kind = r.nextInt(4);
            int back = i == 0 ? 0 : 1 + r.nextInt(i), few = 1 + r.nextInt(30);
            byte same = (byte) r.nextInt();
            for (int e = i + n; i < e; i++) {
                d[i] = kind == 0 ? same : kind == 1 && back > 0 ? d[i - back] : kind == 2 ? (byte) r.nextInt(few) : (byte) r.nextInt();
            }
        }
        return d;
    }

    @Test void everyoneCanUnpackWhatWePack() throws Exception {
        Random r = new Random(2);
        Pack pack = new Pack();
        Unpack unpack = new Unpack();
        Inflater java = new Inflater();
        for (int i = 0; i < 3_000; i++) {
            byte[] d = data(r), theirs = new byte[d.length], ours = new byte[d.length];
            int n = pack.pack(d, d.length);
            java.reset();
            java.setInput(pack.result(), 0, n);
            assertEquals(d.length, java.inflate(theirs));
            assertArrayEquals(d, theirs);
            assertTrue(java.finished() || java.inflate(new byte[1]) == 0 && java.finished());
            assertTrue(unpack.unpack(pack.result(), 0, n, ours, 0, d.length));
            assertArrayEquals(d, ours);
        }
    }

    /** What others packed comes out right, and what's broken is refused or comes out the same as Java's. */
    @Test void weCanUnpackWhatOthersPack() {
        Random r = new Random(3);
        Unpack unpack = new Unpack();
        for (int i = 0; i < 3_000; i++) {
            byte[] d = data(r), packed = new byte[d.length * 2 + 100], out = new byte[d.length];
            Deflater java = new Deflater(r.nextInt(10));
            java.setStrategy(r.nextInt(3));
            java.setInput(d);
            java.finish();
            int n = 0;
            // the first call after changing the strategy gives nothing
            while (!java.finished()) n += java.deflate(packed, n, packed.length - n);
            java.end();
            assertTrue(unpack.unpack(packed, 0, n, out, 0, d.length));
            assertArrayEquals(d, out);

            packed[r.nextInt(n)] ^= (byte) (1 << r.nextInt(8));
            if (!unpack.unpack(packed, 0, n, out, 0, d.length)) continue;
            Inflater check = new Inflater();
            check.setInput(packed, 0, n);
            byte[] theirs = new byte[d.length];
            try {
                assertEquals(d.length, check.inflate(theirs));
            } catch (java.util.zip.DataFormatException e) {
                throw new AssertionError("took what Java refuses", e);
            } finally {
                check.end();
            }
            assertArrayEquals(theirs, out);
        }
    }
}
