package vantix.speed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Redstone power around a block, looking at each neighbour through one {@link Peek} and leaving out air. */
public final class Signals {
    private Signals() {}

    /** Down, up, north, south, west, east, as the game does. */
    private static final Direction[] ALL = Direction.values();

    /** The most power the block gets from any side. Stops at the first side with at least enough. */
    public static int best(Level level, BlockPos at, int enough) {
        Peek peek = new Peek(level);
        int x = at.getX(), y = at.getY(), z = at.getZ(), best = 0;
        for (Direction d : ALL) {
            int nx = x + d.getStepX(), ny = y + d.getStepY(), nz = z + d.getStepZ();
            BlockState s = peek.at(nx, ny, nz);
            if (s.isAir()) continue;
            BlockPos p = new BlockPos(nx, ny, nz);
            int n = StateNotes.mute(s) ? 0 : s.getSignal(level, p, d);
            if (s.isRedstoneConductor(level, p)) n = Math.max(n, through(peek, level, nx, ny, nz));
            if (n >= enough) return n;
            if (n > best) best = n;
        }
        return best;
    }

    /** What the blocks around a solid one put into it. */
    public static int through(Peek peek, Level level, int x, int y, int z) {
        int best = 0;
        for (Direction d : ALL) {
            int nx = x + d.getStepX(), ny = y + d.getStepY(), nz = z + d.getStepZ();
            BlockState s = peek.at(nx, ny, nz);
            if (StateNotes.mute(s)) continue;
            best = Math.max(best, s.getDirectSignal(level, new BlockPos(nx, ny, nz), d));
            if (best >= 15) return best;
        }
        return best;
    }
}
