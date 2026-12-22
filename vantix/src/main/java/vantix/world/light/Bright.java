package vantix.world.light;

import java.util.Arrays;

/**
 * The blocks of one area that light spreads from next, the brightest first. That way a block mostly gets its final light
 * the first time it's reached, while in the order they came in it could be raised several times.
 */
final class Bright {
    private static final int FAR = 1 << 19, DEEP = 1 << 11;
    /** What a step in each direction adds to a place. */
    private static final long[] STEP = {-1L << 8, 1L << 8, -1L << 20, 1L << 20, -1L << 40, 1L << 40};

    private final long[][] lists = new long[16][64];
    private final int[] sizes = new int[16];
    private int top, count;
    private int baseX, baseZ;

    /** The block that {@link #next} took. */
    int x, y, z, entry;
    private long place;

    /** Places are kept as how far they are from this one, which is somewhere in the area. */
    void base(int x, int z) {
        baseX = x - FAR;
        baseZ = z - FAR;
    }

    void add(int x, int y, int z, int entry) {
        put((long) (x - baseX) << 40 | (long) (z - baseZ) << 20 | (long) (y + DEEP) << 8, entry);
    }

    /** Adds the block next to the one that {@link #next} took. */
    void step(int way, int entry) { put(place + STEP[way], entry); }

    private void put(long place, int entry) {
        int level = entry & 15, n = sizes[level];
        long[] list = lists[level];
        if (n == list.length) lists[level] = list = Arrays.copyOf(list, n * 2);
        list[n] = place | entry >> 4;
        sizes[level] = n + 1;
        count++;
        if (level > top) top = level;
    }

    /** Takes the next block, or gives false when there are no more. */
    boolean next() {
        if (count == 0) return false;
        while (sizes[top] == 0) top--;
        long l = lists[top][--sizes[top]];
        count--;
        x = (int) (l >>> 40) + baseX;
        z = (int) (l >>> 20 & 0xFFFFF) + baseZ;
        y = (int) (l >>> 8 & 0xFFF) - DEEP;
        entry = (int) (l & 255) << 4 | top;
        place = l & ~255L;
        return true;
    }

    /** Lets go of the memory that one very big change needed. */
    void rest() {
        for (int i = 0; i < 16; i++) if (lists[i].length > 1 << 14) lists[i] = new long[64];
    }
}
