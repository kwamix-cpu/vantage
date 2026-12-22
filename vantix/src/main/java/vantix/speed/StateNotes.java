package vantix.speed;

import net.minecraft.world.level.block.state.BlockState;

/** What a block state remembers about itself, worked out the first time someone asks. */
public interface StateNotes {
    int KNOWN = 1, REACHING = 2, QUIET = 4, FULL = 8, OPEN = 16;

    int vantix$notes();

    static int of(BlockState s) { return ((StateNotes) s).vantix$notes(); }

    /** Its shape can reach outside its own block. */
    static boolean reaching(BlockState s) { return (of(s) & REACHING) != 0; }

    /** Nothing happens to an entity that is in it. */
    static boolean quiet(BlockState s) { return (of(s) & QUIET) != 0; }
}
