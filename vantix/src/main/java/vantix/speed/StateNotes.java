package vantix.speed;

import net.minecraft.world.level.block.state.BlockState;

/** What a block state remembers about itself, worked out the first time someone asks. */
public interface StateNotes {
    int KNOWN = 1, REACHING = 2, QUIET = 4, FULL = 8, OPEN = 16, MUTE = 32;
    /** Where the power of a redstone wire starts. */
    int POWER = 8;

    int vantix$notes();

    static int of(BlockState s) { return ((StateNotes) s).vantix$notes(); }

    /** Its shape can reach outside its own block. */
    static boolean reaching(BlockState s) { return (of(s) & REACHING) != 0; }

    /** It never powers anything by itself. */
    static boolean mute(BlockState s) { return (of(s) & MUTE) != 0; }

    /** Nothing happens to an entity that is in it. */
    static boolean quiet(BlockState s) { return (of(s) & QUIET) != 0; }
}
