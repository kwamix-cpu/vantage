package vantix.terrain;

import net.minecraft.core.Direction;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/** Which sides of a section can be seen from which others through it. */
final class Sight {
    private static final Direction[] ALL = Direction.values();
    /** Blocks in the way, and later those that were looked at too: a row of 16 for each z and y. */
    private final short[] rows = new short[256];
    private final short[] todo = new short[4096];
    private int solid;

    void start() {
        solid = 0;
        Arrays.fill(rows, (short) 0);
    }

    void solid(int x, int y, int z) {
        rows[y << 4 | z] |= (short) (1 << x);
        solid++;
    }

    Walls end(Walls.Solid blocks) {
        Walls out = new Walls();
        if (solid >= 64) out.find(cells(), blocks);
        if (solid < 256) out.setAll(true);
        else if (solid == 4096) out.setAll(false);
        else for (int row = 0; row < 256; row++) {
            int y = row >> 4, z = row & 15, edge = y == 0 || y == 15 || z == 0 || z == 15 ? 0xFFFF : 0x8001, open;
            while ((open = ~rows[row] & edge) != 0) out.add(from(row << 4 | Integer.numberOfTrailingZeros(open)));
        }
        return out;
    }

    /** The cells of 4 blocks each way that are full. */
    private long cells() {
        long out = 0;
        for (int cell = 0; cell < 16; cell++) {
            int first = (cell >> 2) << 6 | (cell & 3) << 2, all = 0xFFFF;
            for (int y = 0; y < 4 && all != 0; y++) for (int z = 0; z < 4; z++) all &= rows[first + (y << 4) + z];
            for (int x = 0; x < 4; x++) if ((all >> x * 4 & 15) == 15) out |= 1L << (cell << 2 | x);
        }
        return out;
    }

    private Set<Direction> from(int start) {
        int sides = 0, left = 0;
        rows[start >> 4] |= (short) (1 << (start & 15));
        todo[left++] = (short) start;
        while (left > 0) {
            int i = todo[--left], x = i & 15, z = i >> 4 & 15, y = i >> 8;
            if (y == 0) sides |= 1; else left = to(i - 256, left);
            if (y == 15) sides |= 2; else left = to(i + 256, left);
            if (z == 0) sides |= 4; else left = to(i - 16, left);
            if (z == 15) sides |= 8; else left = to(i + 16, left);
            if (x == 0) sides |= 16; else left = to(i - 1, left);
            if (x == 15) sides |= 32; else left = to(i + 1, left);
        }
        Set<Direction> out = EnumSet.noneOf(Direction.class);
        for (int d = 0; d < 6; d++) if ((sides >> d & 1) != 0) out.add(ALL[d]);
        return out;
    }

    private int to(int i, int left) {
        int row = rows[i >> 4], bit = 1 << (i & 15);
        if ((row & bit) != 0) return left;
        rows[i >> 4] = (short) (row | bit);
        todo[left] = (short) i;
        return left + 1;
    }
}
