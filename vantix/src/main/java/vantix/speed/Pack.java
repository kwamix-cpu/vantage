package vantix.speed;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.zip.Adler32;

/**
 * Packs data as zlib (RFC 1950 and 1951), for the packets a world you host sends to others. It looks for repeats in the
 * last two places that started the same, which is quick and gets close to what a slower search finds in chunk data. One
 * per connection.
 */
public final class Pack {
    private static final VarHandle LONG = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);
    private static final VarHandle INT = MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.LITTLE_ENDIAN);

    private static final int HASH = 14, WINDOW = 32768, SHORTEST = 4, LONGEST = 258;
    /** The most found pieces in one block; each block has its own codes. */
    private static final int PIECES = 1 << 14;
    private static final byte[] ORDER = {16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15};

    /** The symbol of each length (3 to 258), and where each symbol starts and how many bits follow it. */
    private static final byte[] LEN_SYM = new byte[259];
    private static final int[] LEN_BASE = new int[29], LEN_MORE = new int[29], DIST_BASE = new int[30], DIST_MORE = new int[30];

    static {
        for (int i = 0, base = 3; i < 28; i++) {
            LEN_BASE[i] = base;
            LEN_MORE[i] = i < 8 ? 0 : (i >> 2) - 1;
            int next = base + (1 << LEN_MORE[i]);
            for (; base < next; base++) LEN_SYM[base] = (byte) i;
        }
        LEN_BASE[28] = 258;
        LEN_SYM[258] = 28;
        for (int i = 0, base = 1; i < 30; i++) {
            DIST_BASE[i] = base;
            DIST_MORE[i] = i < 4 ? 0 : (i >> 1) - 1;
            base += 1 << DIST_MORE[i];
        }
    }

    private static int distSym(int d) {
        int v = d - 1;
        if (v < 4) return v;
        int top = 31 - Integer.numberOfLeadingZeros(v);
        return 2 * top + (v >> top - 1 & 1);
    }

    /** Where something starting like this was last, and the time before; as positions counted on over all packets. */
    private final int[] last = new int[2 << HASH];
    private int base = WINDOW + 1;
    /** Each piece: how many bytes are as they are, then the length and distance of a repeat. */
    private final int[] plain = new int[PIECES + 1], repeat = new int[PIECES + 1];
    private final int[] litCount = new int[288], distCount = new int[30], lenCount = new int[19];
    private final byte[] bits = new byte[288 + 30], lenBits = new byte[19];
    private final int[] litCode = new int[288], distCode = new int[30], lenCode = new int[19];
    private final int[] sorted = new int[288], heap = new int[576], parent = new int[576], runs = new int[320];
    private final Adler32 sum = new Adler32();

    private byte[] out = new byte[0];
    private int to, filled;
    private long buffer;

    /** Packs the first {@code n} bytes. The result is in {@link #result()} until the next time. */
    public int pack(byte[] in, int n) {
        // stored as it is at worst: 5 bytes for each 65535, and each block can write a bit past its end
        int most = n + n / 65535 * 5 + 5 + 6 + 64;
        if (out.length < most) out = new byte[Math.max(most, out.length * 2)];
        out[0] = 0x78;
        out[1] = 0x5E;
        to = 2;
        filled = 0;
        buffer = 0;
        if (base > Integer.MAX_VALUE - n - 2 * WINDOW) {
            Arrays.fill(last, 0);
            base = WINDOW + 1;
        }
        find(in, n);
        base += n + WINDOW + 1;
        flushBits();
        sum.reset();
        sum.update(in, 0, n);
        int s = (int) sum.getValue();
        out[to++] = (byte) (s >> 24);
        out[to++] = (byte) (s >> 16);
        out[to++] = (byte) (s >> 8);
        out[to++] = (byte) s;
        return to;
    }

    public byte[] result() { return out; }

    private void find(byte[] in, int n) {
        int[] table = last, plain = this.plain, repeat = this.repeat, lit = litCount, dist = distCount;
        int base = this.base, at = 0, from = 0, start = 0, pieces = 0, end = n - 12;
        Arrays.fill(lit, 0);
        Arrays.fill(dist, 0);
        while (at < end) {
            int here = (int) INT.get(in, at);
            int h = (here * 0x9E3779B1 >>> 32 - HASH) << 1;
            int a = table[h] - base, b = table[h + 1] - base;
            table[h] = at + base;
            table[h + 1] = a + base;
            int len = 0, d = 0;
            if (a >= 0 && at - a <= WINDOW && (int) INT.get(in, a) == here) {
                len = same(in, a, at, n);
                d = at - a;
            }
            if (len < 32 && b >= 0 && at - b <= WINDOW && (int) INT.get(in, b) == here) {
                int l = same(in, b, at, n);
                if (l > len) {
                    len = l;
                    d = at - b;
                }
            }
            if (len < SHORTEST) {
                // the longer nothing is found, the bigger the steps
                at += 1 + Math.min(at - from >> 6, 127);
                if (at - start > 1 << 21 && at < end) {
                    for (int i = from; i < at; i++) lit[in[i] & 255]++;
                    write(in, start, at, pieces, at - from, false);
                    start = from = at;
                    pieces = 0;
                    Arrays.fill(lit, 0);
                    Arrays.fill(dist, 0);
                }
                continue;
            }
            while (at > from && at > d && len < LONGEST && in[at - 1] == in[at - d - 1]) {
                at--;
                len++;
            }
            for (int i = from; i < at; i++) lit[in[i] & 255]++;
            plain[pieces] = at - from;
            repeat[pieces++] = len << 16 | d - 1;
            lit[257 + LEN_SYM[len]]++;
            dist[distSym(d)]++;
            int until = at + len;
            if (until < end) {
                // two of the places inside, so what follows can be found too
                int p = at + 1, q = until - 1;
                h = ((int) INT.get(in, p) * 0x9E3779B1 >>> 32 - HASH) << 1;
                table[h + 1] = table[h];
                table[h] = p + base;
                h = ((int) INT.get(in, q) * 0x9E3779B1 >>> 32 - HASH) << 1;
                table[h + 1] = table[h];
                table[h] = q + base;
            }
            at = from = until;
            if (pieces == PIECES) {
                write(in, start, from, pieces, 0, from == n);
                if (from == n) return;
                start = from;
                pieces = 0;
                Arrays.fill(lit, 0);
                Arrays.fill(dist, 0);
            }
        }
        for (int i = from; i < n; i++) lit[in[i] & 255]++;
        write(in, start, n, pieces, n - from, true);
    }

    /** How many bytes are the same from these two places on; four are for sure. */
    private static int same(byte[] in, int a, int b, int n) {
        int most = Math.min(LONGEST, n - b), l = 4;
        while (l + 8 <= most) {
            long x = (long) LONG.get(in, a + l) ^ (long) LONG.get(in, b + l);
            if (x != 0) return l + (Long.numberOfTrailingZeros(x) >> 3);
            l += 8;
        }
        while (l < most && in[a + l] == in[b + l]) l++;
        return l;
    }

    private void bits(int value, int n) {
        buffer |= (long) value << filled;
        filled += n;
        if (filled >= 32) {
            INT.set(out, to, (int) buffer);
            to += 4;
            buffer >>>= 32;
            filled -= 32;
        }
    }

    private void flushBits() {
        while (filled > 0) {
            out[to++] = (byte) buffer;
            buffer >>>= 8;
            filled -= 8;
        }
        filled = 0;
        buffer = 0;
    }

    /** Writes one block: {@code pieces} pieces and then {@code rest} bytes as they are. */
    private void write(byte[] in, int start, int end, int pieces, int rest, boolean done) {
        litCount[256] = 1;
        lengths(litCount, 286, 15, bits, 0);
        int nl = 286;
        while (nl > 257 && bits[nl - 1] == 0) nl--;
        lengths(distCount, 30, 15, bits, nl);
        int nd = 30;
        while (nd > 1 && bits[nl + nd - 1] == 0) nd--;

        // the lengths of the codes are packed too
        int all = nl + nd, r = 0;
        Arrays.fill(lenCount, 0);
        for (int i = 0; i < all; ) {
            int b = bits[i], j = i + 1;
            while (j < all && bits[j] == b) j++;
            int run = j - i;
            i = j;
            if (b != 0) {
                runs[r++] = b;
                lenCount[b]++;
                run--;
            }
            while (run >= 3) {
                int k, sym;
                if (b != 0) {
                    sym = 16;
                    k = Math.min(run, 6);
                } else {
                    k = Math.min(run, 138);
                    sym = k > 10 ? 18 : 17;
                }
                runs[r++] = sym | k - (sym == 18 ? 11 : 3) << 8;
                lenCount[sym]++;
                run -= k;
            }
            while (run-- > 0) {
                runs[r++] = b;
                lenCount[b]++;
            }
        }
        lengths(lenCount, 19, 7, lenBits, 0);
        int nc = 19;
        while (nc > 4 && lenBits[ORDER[nc - 1]] == 0) nc--;

        long size = 3 + 14 + 3L * nc + lenCount[16] * 2L + lenCount[17] * 3L + lenCount[18] * 7L;
        for (int i = 0; i < 19; i++) size += (long) lenCount[i] * lenBits[i];
        for (int i = 0; i < nl; i++) size += (long) litCount[i] * (bits[i] + (i > 264 ? LEN_MORE[i - 257] : 0));
        for (int i = 0; i < nd; i++) size += (long) distCount[i] * (bits[nl + i] + DIST_MORE[i]);
        int l = end - start;
        if (size >= 8L * l + (l / 65535 + 1) * 40L) {
            stored(in, start, end, done);
            return;
        }

        bits((done ? 1 : 0) | 2 << 1, 3);
        bits(nl - 257 | nd - 1 << 5 | nc - 4 << 10, 14);
        for (int i = 0; i < nc; i++) bits(lenBits[ORDER[i]], 3);
        codes(lenBits, 0, 19, lenCode);
        for (int i = 0; i < r; i++) {
            int s = runs[i] & 255;
            bits(lenCode[s] >>> 4, lenCode[s] & 15);
            if (s >= 16) bits(runs[i] >> 8, s == 16 ? 2 : s == 17 ? 3 : 7);
        }
        codes(bits, 0, nl, litCode);
        codes(bits, nl, nd, distCode);
        body(in, start, pieces, rest);
    }

    private void body(byte[] in, int at, int pieces, int rest) {
        byte[] out = this.out;
        int[] lit = litCode, dist = distCode;
        long buf = buffer;
        int n = filled, to = this.to;
        LONG.set(out, to, buf);
        to += n >> 3;
        buf >>>= n & ~7;
        n &= 7;
        for (int i = 0; i <= pieces; i++) {
            int until = at + (i == pieces ? rest : plain[i]);
            // up to three codes of 15 bits fit before anything has to be written
            for (; at + 3 <= until; at += 3) {
                int a = lit[in[at] & 255], b = lit[in[at + 1] & 255], c = lit[in[at + 2] & 255];
                buf |= (long) (a >>> 4) << n;
                n += a & 15;
                buf |= (long) (b >>> 4) << n;
                n += b & 15;
                buf |= (long) (c >>> 4) << n;
                n += c & 15;
                LONG.set(out, to, buf);
                to += n >> 3;
                buf >>>= n & ~7;
                n &= 7;
            }
            for (; at < until; at++) {
                int a = lit[in[at] & 255];
                buf |= (long) (a >>> 4) << n;
                n += a & 15;
            }
            int code, d = 0;
            if (i == pieces) {
                code = lit[256];
                buf |= (long) (code >>> 4) << n;
                n += code & 15;
            } else {
                int len = repeat[i] >>> 16, s = LEN_SYM[len];
                d = (repeat[i] & 0xFFFF) + 1;
                at += len;
                LONG.set(out, to, buf);
                to += n >> 3;
                buf >>>= n & ~7;
                n &= 7;
                code = lit[257 + s];
                buf |= (long) (code >>> 4) << n;
                n += code & 15;
                buf |= (long) (len - LEN_BASE[s]) << n;
                n += LEN_MORE[s];
                s = distSym(d);
                code = dist[s];
                buf |= (long) (code >>> 4) << n;
                n += code & 15;
                buf |= (long) (d - DIST_BASE[s]) << n;
                n += DIST_MORE[s];
            }
            LONG.set(out, to, buf);
            to += n >> 3;
            buf >>>= n & ~7;
            n &= 7;
        }
        buffer = buf;
        filled = n;
        this.to = to;
    }

    private void stored(byte[] in, int start, int end, boolean done) {
        do {
            int l = Math.min(65535, end - start);
            bits(done && start + l == end ? 1 : 0, 3);
            flushBits();
            out[to++] = (byte) l;
            out[to++] = (byte) (l >> 8);
            out[to++] = (byte) ~l;
            out[to++] = (byte) (~l >> 8);
            System.arraycopy(in, start, out, to, l);
            to += l;
            start += l;
        } while (start < end);
    }

    /** How many bits each symbol gets: the more often it comes up, the fewer, and none more than {@code most}. */
    private void lengths(int[] counts, int symbols, int most, byte[] into, int at) {
        int[] sorted = this.sorted, w = heap, up = parent;
        int n = 0;
        for (int i = 0; i < symbols; i++) {
            into[at + i] = 0;
            if (counts[i] != 0) sorted[n++] = counts[i] << 9 | i;
        }
        if (n < 2) {
            // a code of two symbols at least, as not every way of unpacking takes less
            int only = n == 0 ? 0 : sorted[0] & 511;
            into[at + only] = 1;
            into[at + (only == 0 ? 1 : 0)] = 1;
            return;
        }
        Arrays.sort(sorted, 0, n);
        // join the two rarest again and again: the symbols and the joined ones are both in order already
        int leaf = 0, joined = n, next = n;
        for (int i = 0; i < n; i++) w[i] = sorted[i] >>> 9;
        for (; next < 2 * n - 1; next++) {
            int a = leaf < n && (joined >= next || w[leaf] <= w[joined]) ? leaf++ : joined++;
            int b = leaf < n && (joined >= next || w[leaf] <= w[joined]) ? leaf++ : joined++;
            w[next] = w[a] + w[b];
            up[a] = up[b] = next;
        }
        int[] c = depths;
        Arrays.fill(c, 0);
        w[2 * n - 2] = 0;
        long over = 0;
        for (int i = 2 * n - 3; i >= 0; i--) {
            int depth = w[i] = w[up[i]] + 1;
            if (i < n) {
                int b = Math.min(depth, most);
                c[b]++;
                over += 1L << most - b;
            }
        }
        // too long ones were cut, which takes up more than there is: make others longer until it fits
        for (over -= 1L << most; over > 0; over--) {
            int b = most - 1;
            while (c[b] == 0) b--;
            c[b]--;
            c[b + 1] += 2;
            c[most]--;
        }
        int i = 0;
        for (int b = most; b > 0; b--) for (int k = c[b]; k > 0; k--) into[at + (sorted[i++] & 511)] = (byte) b;
    }

    private final int[] depths = new int[16], first = new int[17];

    /** The codes that go with the bits, from the lowest bit on, with how many there are in the lowest four. */
    private void codes(byte[] bits, int at, int symbols, int[] into) {
        int[] c = depths, f = first;
        Arrays.fill(c, 0);
        for (int i = 0; i < symbols; i++) c[bits[at + i]]++;
        c[0] = 0;
        f[0] = 0;
        for (int b = 1, code = 0; b < 16; b++) f[b] = code = code + c[b - 1] << 1;
        for (int i = 0; i < symbols; i++) {
            int b = bits[at + i];
            into[i] = b == 0 ? 0 : Integer.reverse(f[b]++) >>> 32 - b << 4 | b;
        }
    }
}
