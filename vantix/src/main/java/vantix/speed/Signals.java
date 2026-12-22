package vantix.speed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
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

    /**
     * The power a redstone wire should have: what the blocks around it give, or one less than the strongest wire
     * next to it. Wires give nothing to each other through blocks, so they only count for the second.
     */
    public static int wire(Level level, BlockPos at) {
        Peek peek = new Peek(level);
        int x = at.getX(), y = at.getY(), z = at.getZ(), best = 0, wires = 0;
        // the block above first, as wires on higher blocks only reach down past one that isn't solid
        BlockState top = peek.at(x, y + 1, z);
        boolean roof = false;
        if (!top.isAir()) {
            BlockPos p = new BlockPos(x, y + 1, z);
            roof = top.isRedstoneConductor(level, p);
            best = given(peek, level, top, p, Direction.UP, roof);
            if (best >= 15) return 15;
        }
        BlockState floor = peek.at(x, y - 1, z);
        if (!floor.isAir()) {
            BlockPos p = new BlockPos(x, y - 1, z);
            best = Math.max(best, given(peek, level, floor, p, Direction.DOWN, floor.isRedstoneConductor(level, p)));
            if (best >= 15) return 15;
        }
        for (int i = 2; i < 6; i++) {
            Direction d = ALL[i];
            int nx = x + d.getStepX(), nz = z + d.getStepZ();
            BlockState s = peek.at(nx, y, nz);
            boolean solid = false;
            if (!s.isAir()) {
                if (s.getBlock() == Blocks.REDSTONE_WIRE) {
                    wires = Math.max(wires, power(s));
                } else {
                    BlockPos p = new BlockPos(nx, y, nz);
                    solid = s.isRedstoneConductor(level, p);
                    best = Math.max(best, given(peek, level, s, p, d, solid));
                    if (best >= 15) return 15;
                }
            }
            if (solid && roof) continue;
            s = peek.at(nx, solid ? y + 1 : y - 1, nz);
            if (s.getBlock() == Blocks.REDSTONE_WIRE) wires = Math.max(wires, power(s));
        }
        return Math.max(best, wires - 1);
    }

    /** How strong a wire is, for the game's own wire only. */
    public static int power(BlockState wire) { return StateNotes.of(wire) >> StateNotes.POWER; }

    private static int given(Peek peek, Level level, BlockState s, BlockPos p, Direction d, boolean solid) {
        int best = StateNotes.mute(s) || s.getBlock() == Blocks.REDSTONE_WIRE ? 0 : s.getSignal(level, p, d);
        if (!solid || best >= 15) return best;
        int x = p.getX(), y = p.getY(), z = p.getZ();
        for (Direction e : ALL) {
            int nx = x + e.getStepX(), ny = y + e.getStepY(), nz = z + e.getStepZ();
            BlockState n = peek.at(nx, ny, nz);
            if (StateNotes.mute(n) || n.getBlock() == Blocks.REDSTONE_WIRE) continue;
            best = Math.max(best, n.getDirectSignal(level, new BlockPos(nx, ny, nz), e));
            if (best >= 15) return best;
        }
        return best;
    }
}
