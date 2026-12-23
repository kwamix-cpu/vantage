package vantix.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/**
 * Puts the sections in order, nearest first: less then gets drawn that's covered later, and glass and water need it.
 * On a line from the camera each section is more steps away than the one before, and so is each region. So regions can
 * be kept together, and sections that are as many steps away can go in any order: there those with the same kind of
 * order for the sides of their glass and water are put next to each other, to be drawn in one go.
 */
public final class Nearest {
    private long[] keys = new long[256];
    private int count, cx, cy, cz;
    private final int bits;

    /** The size of the regions to keep together, as a number of bits of the place of a section. 9 for none. */
    public Nearest(int bits) { this.bits = bits; }

    public void start(Vec3 camera) {
        count = 0;
        cx = SectionPos.blockToSectionCoord(camera.x);
        cy = SectionPos.blockToSectionCoord(camera.y);
        cz = SectionPos.blockToSectionCoord(camera.z);
    }

    /** Adds the section at a corner. Own: whether its sides have an order of their own. */
    public void add(int index, BlockPos at, boolean own) {
        int x = at.getX() >> 4, y = at.getY() >> 4, z = at.getZ() >> 4;
        int steps = Math.min(511, Math.abs(x - cx) + Math.abs(y - cy) + Math.abs(z - cz));
        long key = steps;
        if (bits < 9) {
            int rx = (x >> bits) - (cx >> bits), ry = (y >> bits) - (cy >> bits), rz = (z >> bits) - (cz >> bits);
            key |= (long) Math.min(127, Math.abs(rx) + Math.abs(ry) + Math.abs(rz)) << 27 | (rx & 63L) << 21 | (ry & 63L) << 15 | (rz & 63L) << 9;
        }
        // the other way around at every other step, so the last of one goes with the first of the next
        key = key << 1 | (own == ((steps & 1) == 0) ? 1 : 0);
        if (count == keys.length) keys = Arrays.copyOf(keys, count * 2);
        keys[count++] = key << 24 | index;
    }

    public int sort() {
        Arrays.sort(keys, 0, count);
        return count;
    }

    public int get(int i) { return (int) keys[i] & 0xFFFFFF; }
}
