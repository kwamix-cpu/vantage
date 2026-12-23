package vantix.draw;

import net.minecraft.world.level.block.state.BlockState;
import vantix.perf.Performance;

/** The blocks and the light under mobs, for their shadows: looked up once a tick, also when many mobs stand together. */
public final class Ground {
    private static final int PLACES = 1 << 12;

    private static final long[] BLOCKS = new long[PLACES], LIGHTS = new long[PLACES];
    private static final int[] BLOCK_TICKS = new int[PLACES], LIGHT_TICKS = new int[PLACES], LIGHT = new int[PLACES];
    private static final BlockState[] BLOCK = new BlockState[PLACES];

    private Ground() {}

    private static int place(long pos) { return (int) (pos * 0x9E3779B97F4A7C15L >>> 52); }

    /** The block here, or null if it has to be looked up. */
    public static BlockState block(long pos) {
        int at = place(pos);
        return BLOCKS[at] == pos && BLOCK_TICKS[at] == Performance.ticks() ? BLOCK[at] : null;
    }

    public static BlockState block(long pos, BlockState state) {
        int at = place(pos);
        BLOCKS[at] = pos;
        BLOCK_TICKS[at] = Performance.ticks();
        return BLOCK[at] = state;
    }

    /** The light here, or -1 if it has to be looked up. */
    public static int light(long pos) {
        int at = place(pos);
        return LIGHTS[at] == pos && LIGHT_TICKS[at] == Performance.ticks() ? LIGHT[at] : -1;
    }

    public static int light(long pos, int light) {
        int at = place(pos);
        LIGHTS[at] = pos;
        LIGHT_TICKS[at] = Performance.ticks();
        return LIGHT[at] = light;
    }
}
