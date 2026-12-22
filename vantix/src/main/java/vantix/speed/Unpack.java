package vantix.speed;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.zip.Adler32;

/**
 * Unpacks zlib data (RFC 1950 and 1951) from one array into another, for the packets a server sends. It's only for data
 * that is all there and as long as announced. It gives up on everything else, and the game's own way then says what's
 * wrong with it. One per connection.
 */
public final class Unpack {
    private static final VarHandle LONG = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);

    /**
     * What a code stands for, in one number: how many bits it has (the lowest 5), a kind, how many more bits follow (8 up),
     * and from 16 up a byte, the start of a length or distance, or where the second table for longer codes is.
     */
    private static final int LITERAL = 0x8000, END = 0x4000, LONGER = 0x2000, WRONG = 0x6000, KINDS = 0xE000;
    private static final int LIT_BITS = 11, DIST_BITS = 9, LEN_BITS = 7;

    private static final int[] LIT = new int[288], DIST = new int[32], PLAIN = new int[19];
    private static final byte[] ORDER = {16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15};
    private static final int[] FIXED_LIT, FIXED_DIST;

    static {
        for (int i = 0; i < 256; i++) LIT[i] = i << 16 | LITERAL;
        LIT[256] = END;
        for (int i = 0, base = 3; i < 28; i++) {
            int more = i < 8 ? 0 : (i >> 2) - 1;
            LIT[257 + i] = base << 16 | more << 8;
            base += 1 << more;
        }
        LIT[285] = 258 << 16;
        LIT[286] = LIT[287] = WRONG;
        for (int i = 0, base = 1; i < 30; i++) {
            int more = i < 4 ? 0 : (i >> 1) - 1;
            DIST[i] = base << 16 | more << 8;
            base += 1 << more;
        }
        DIST[30] = DIST[31] = WRONG;
        for (int i = 0; i < 19; i++) PLAIN[i] = i << 16;
        byte[] l = new byte[320];
        Arrays.fill(l, 0, 144, (byte) 8);
        Arrays.fill(l, 144, 256, (byte) 9);
        Arrays.fill(l, 256, 280, (byte) 7);
        Arrays.fill(l, 280, 288, (byte) 8);
        Arrays.fill(l, 288, 320, (byte) 5);
        Unpack u = new Unpack();
        u.table(l, 0, 288, LIT, LIT_BITS, FIXED_LIT = new int[1 << 9]);
        u.table(l, 288, 32, DIST, DIST_BITS, FIXED_DIST = new int[1 << 5]);
    }

    // room for the second tables too: the most there can be for these sizes is 2342 and 594
    private final int[] lit = new int[2560], dist = new int[1024], len = new int[1 << LEN_BITS];
    private final byte[] lengths = new byte[320 + 138];
    private final int[] count = new int[16], first = new int[17];
    private final short[] sorted = new short[288];
    private final Adler32 sum = new Adler32();

    /** Whether it worked: the data from {@code at} up to {@code end} gave exactly {@code size} bytes from {@code start} on in {@code out}. */
    public boolean unpack(byte[] in, int at, int end, byte[] out, int start, int size) {
        if (end - at < 6 || size > out.length - start) return false;
        int head = (in[at] & 255) << 8 | in[at + 1] & 255;
        // deflate with a window of up to 32 KB, and no dictionary
        if ((head & 0x0F00) != 0x0800 || head >>> 12 > 7 || head % 31 != 0 || (head & 32) != 0) return false;
        int stop = end - 4;
        if (blocks(in, at + 2, stop, out, start, start + size) != start + size) return false;
        sum.reset();
        sum.update(out, start, size);
        return (int) sum.getValue() == ((in[stop] & 255) << 24 | (in[stop + 1] & 255) << 16 | (in[stop + 2] & 255) << 8 | in[stop + 3] & 255);
    }

    /** Where the bytes that came out end, or -1. There's room from {@code start} up to {@code size}. The data has to end right at {@code end}. */
    private int blocks(byte[] in, int at, int end, byte[] out, int start, int size) {
        // from here on whole longs can be read and written past where they're needed
        int inFast = end - 12, outFast = size - 258 - 20;
        long bits = 0;
        int n = 0, to = start;
        boolean last;
        do {
            while (n <= 56 && at < end) {
                bits |= (in[at++] & 255L) << n;
                n += 8;
            }
            if (n < 3) return -1;
            last = (bits & 1) != 0;
            int kind = (int) bits >> 1 & 3;
            bits >>>= 3;
            n -= 3;
            int[] lits, dists;
            int litBits = 9, distBits = 5;
            if (kind == 0) {
                // copied as it is, from the next whole byte on
                int back = n >> 3;
                at -= back;
                bits = 0;
                n = 0;
                if (end - at < 4) return -1;
                int l = in[at] & 255 | (in[at + 1] & 255) << 8, not = in[at + 2] & 255 | (in[at + 3] & 255) << 8;
                at += 4;
                if ((l ^ not) != 0xFFFF || l > end - at || l > size - to) return -1;
                System.arraycopy(in, at, out, to, l);
                at += l;
                to += l;
                continue;
            } else if (kind == 1) {
                lits = FIXED_LIT;
                dists = FIXED_DIST;
            } else if (kind == 2) {
                if (n < 14) return -1;
                int nl = ((int) bits & 31) + 257, nd = ((int) (bits >>> 5) & 31) + 1, nc = ((int) (bits >>> 10) & 15) + 4;
                bits >>>= 14;
                n -= 14;
                if (nl > 286 || nd > 30) return -1;
                byte[] ls = lengths;
                Arrays.fill(ls, 0, 19, (byte) 0);
                for (int i = 0; i < nc; i++) {
                    if (n < 3) {
                        while (n <= 56 && at < end) {
                            bits |= (in[at++] & 255L) << n;
                            n += 8;
                        }
                        if (n < 3) return -1;
                    }
                    ls[ORDER[i]] = (byte) (bits & 7);
                    bits >>>= 3;
                    n -= 3;
                }
                int lenMask = (1 << table(ls, 0, 19, PLAIN, LEN_BITS, len)) - 1;
                if (lenMask == 0) return -1;
                int all = nl + nd;
                for (int i = 0; i < all; ) {
                    if (n < 14) {
                        while (n <= 56 && at < end) {
                            bits |= (in[at++] & 255L) << n;
                            n += 8;
                        }
                    }
                    int e = len[(int) bits & lenMask], c = e & 31, s = e >>> 16;
                    if ((e & KINDS) != 0) return -1;
                    if (s < 16) {
                        if ((n -= c) < 0) return -1;
                        bits >>>= c;
                        ls[i++] = (byte) s;
                        continue;
                    }
                    int more = s == 16 ? 2 : s == 17 ? 3 : 7;
                    if ((n -= c + more) < 0) return -1;
                    bits >>>= c;
                    int times = ((int) bits & (1 << more) - 1) + (s == 18 ? 11 : 3);
                    bits >>>= more;
                    byte what = 0;
                    if (s == 16) {
                        if (i == 0) return -1;
                        what = ls[i - 1];
                    }
                    if (i + times > all) return -1;
                    for (int j = i + times; i < j; ) ls[i++] = what;
                }
                if (ls[256] == 0) return -1;
                lits = lit;
                dists = dist;
                distBits = table(ls, nl, nd, DIST, DIST_BITS, dists);
                litBits = table(ls, 0, nl, LIT, LIT_BITS, lits);
                if (distBits == 0 || litBits == 0) return -1;
            } else {
                return -1;
            }

            int litMask = (1 << litBits) - 1, distMask = (1 << distBits) - 1;
            block:
            {
                while (at <= inFast && to <= outFast) {
                    bits |= (long) LONG.get(in, at) << n;
                    at += 63 - n >> 3;
                    n |= 56;
                    int e = lits[(int) bits & litMask];
                    if ((e & LITERAL) != 0) {
                        // up to three in a row, 11 bits each at most, leaves enough for what may follow
                        bits >>>= e;
                        n -= e & 31;
                        out[to++] = (byte) (e >> 16);
                        e = lits[(int) bits & litMask];
                        if ((e & LITERAL) != 0) {
                            bits >>>= e;
                            n -= e & 31;
                            out[to++] = (byte) (e >> 16);
                            e = lits[(int) bits & litMask];
                            if ((e & LITERAL) != 0) {
                                bits >>>= e;
                                n -= e & 31;
                                out[to++] = (byte) (e >> 16);
                                continue;
                            }
                        }
                        if (n < 48) {
                            bits |= (long) LONG.get(in, at) << n;
                            at += 63 - n >> 3;
                            n |= 56;
                            if (at > end) return -1;
                        }
                    }
                    if ((e & KINDS) != 0) {
                        if ((e & KINDS) == LONGER) {
                            e = lits[(e >>> 16) + ((int) (bits >>> litBits) & (1 << (e >> 8 & 31)) - 1)];
                            if ((e & LITERAL) != 0) {
                                bits >>>= e;
                                n -= e & 31;
                                out[to++] = (byte) (e >> 16);
                                continue;
                            }
                        }
                        if ((e & KINDS) == END) {
                            bits >>>= e;
                            n -= e & 31;
                            break block;
                        }
                        if ((e & KINDS) != 0) return -1;
                    }
                    bits >>>= e;
                    n -= e & 31;
                    int more = e >> 8 & 31, l = (e >>> 16) + ((int) bits & (1 << more) - 1);
                    bits >>>= more;
                    n -= more;
                    e = dists[(int) bits & distMask];
                    if ((e & KINDS) != 0) {
                        if ((e & KINDS) != LONGER) return -1;
                        e = dists[(e >>> 16) + ((int) (bits >>> distBits) & (1 << (e >> 8 & 31)) - 1)];
                        if ((e & KINDS) != 0) return -1;
                    }
                    bits >>>= e;
                    n -= e & 31;
                    more = e >> 8 & 31;
                    int d = (e >>> 16) + ((int) bits & (1 << more) - 1), from = to - d, until = to + l;
                    bits >>>= more;
                    n -= more;
                    if (from < start) return -1;
                    if (d >= 8) {
                        do {
                            LONG.set(out, to, (long) LONG.get(out, from));
                            LONG.set(out, to + 8, (long) LONG.get(out, from + 8));
                            to += 16;
                            from += 16;
                        } while (to < until);
                    } else if (d == 1) {
                        long same = (out[from] & 255L) * 0x0101010101010101L;
                        do {
                            LONG.set(out, to, same);
                            to += 8;
                        } while (to < until);
                    } else {
                        do out[to++] = out[from++]; while (to < until);
                    }
                    to = until;
                }
                // near the end of either, one at a time
                while (true) {
                    while (n <= 56 && at < end) {
                        bits |= (in[at++] & 255L) << n;
                        n += 8;
                    }
                    int e = lits[(int) bits & litMask];
                    if ((e & KINDS) == LONGER) e = lits[(e >>> 16) + ((int) (bits >>> litBits) & (1 << (e >> 8 & 31)) - 1)];
                    if ((n -= e & 31) < 0) return -1;
                    bits >>>= e;
                    if ((e & LITERAL) != 0) {
                        if (to >= size) return -1;
                        out[to++] = (byte) (e >> 16);
                        continue;
                    }
                    if ((e & KINDS) == END) break block;
                    if ((e & KINDS) != 0) return -1;
                    int more = e >> 8 & 31, l = (e >>> 16) + ((int) bits & (1 << more) - 1);
                    if ((n -= more) < 0) return -1;
                    bits >>>= more;
                    e = dists[(int) bits & distMask];
                    if ((e & KINDS) == LONGER) e = dists[(e >>> 16) + ((int) (bits >>> distBits) & (1 << (e >> 8 & 31)) - 1)];
                    if ((e & KINDS) != 0 || (n -= e & 31) < 0) return -1;
                    bits >>>= e;
                    more = e >> 8 & 31;
                    int from = to - (e >>> 16) - ((int) bits & (1 << more) - 1), until = to + l;
                    if ((n -= more) < 0 || from < start || until > size) return -1;
                    bits >>>= more;
                    while (to < until) out[to++] = out[from++];
                }
            }
            // a long read near the end can have taken bits that belong to the checksum
            if (at - (n >> 3) > end) return -1;
        } while (!last);
        return at - (n >> 3) == end ? to : -1;
    }

    /**
     * Makes the table for looking up codes by the next bits, from how many bits each symbol's code has. Codes longer than
     * the table's own bits go on in a second table behind it. Gives how many bits the table is for, 0 if the codes are wrong.
     */
    private int table(byte[] ls, int from, int symbols, int[] what, int max, int[] into) {
        int[] c = count, f = first;
        Arrays.fill(c, 0);
        for (int i = 0; i < symbols; i++) c[ls[from + i]]++;
        int most = 15;
        while (most > 0 && c[most] == 0) most--;
        int used = symbols - c[0];
        if (most == 0) {
            // no distances at all: fine as long as none is used
            into[0] = into[1] = WRONG;
            return what == DIST ? 1 : 0;
        }
        int left = 1;
        for (int l = 1; l <= most; l++) {
            left = (left << 1) - c[l];
            if (left < 0) return 0;
        }
        if (left > 0) {
            // only a single code may leave some unused
            if (used != 1 || most != 1 || what == PLAIN) return 0;
            into[1] = WRONG;
            for (int i = 0; i < symbols; i++) if (ls[from + i] != 0) into[0] = what[i] | 1;
            return 1;
        }
        f[1] = 0;
        for (int l = 1; l < 15; l++) f[l + 1] = f[l] + c[l];
        short[] order = sorted;
        for (int i = 0; i < symbols; i++) {
            int l = ls[from + i];
            if (l != 0) order[f[l]++] = (short) i;
        }
        int code = 0, i = 0, size = 1;
        int bits = Math.min(most, max);
        // the codes come with their bits the other way round; the table doubles with each bit
        for (int l = 1; l <= bits; l++) {
            System.arraycopy(into, 0, into, size, size);
            size <<= 1;
            for (int k = c[l]; k > 0; k--) {
                into[code] = what[order[i++]] | l;
                code = next(code, l);
            }
        }
        if (most == bits) return bits;
        int mask = size - 1, start = 0, sub = 0, room = size, now = -1;
        for (int l = bits + 1; l <= most; l++) {
            for (int k = c[l]; k > 0; k--) {
                if ((code & mask) != now) {
                    now = code & mask;
                    start = room;
                    // big enough for the longest code that starts like this
                    sub = l - bits;
                    int free = (1 << sub) - k;
                    for (int m = l; free > 0 && m < most; ) {
                        sub++;
                        free = (free << 1) - c[++m];
                    }
                    room += 1 << sub;
                    if (room > into.length) return 0;
                    into[now] = start << 16 | sub << 8 | LONGER | bits;
                }
                int e = what[order[i++]] | l;
                for (int j = code >>> bits, step = 1 << l - bits; j < 1 << sub; j += step) into[start + j] = e;
                code = next(code, l);
            }
        }
        return bits;
    }

    /** The next code of that many bits, for codes read from their lowest bit. */
    private static int next(int code, int bits) {
        int all = (1 << bits) - 1;
        if (code == all) return 0;
        int high = 31 - Integer.numberOfLeadingZeros(code ^ all);
        return code & (1 << high) - 1 | 1 << high;
    }
}
