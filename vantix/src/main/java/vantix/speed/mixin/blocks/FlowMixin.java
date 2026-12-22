package vantix.speed.mixin.blocks;

import com.google.common.collect.Maps;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.speed.Peek;
import vantix.speed.StateNotes;

import java.util.Map;

/**
 * Where water goes: to the side with the closest hole. The game tries every way there one after another; this looks at the
 * places one step away, then two and so on, and each place only once.
 */
@Mixin(FlowingFluid.class)
abstract class FlowMixin {
    /** Cells around the start, far enough for four steps after the first one and the edge. */
    @Unique private static final int vantix$W = 16, vantix$MID = 8;

    @Shadow protected abstract int getSlopeFindDistance(LevelReader level);

    @Shadow protected abstract FluidState getNewLiquid(ServerLevel level, BlockPos pos, BlockState state);

    @Shadow public abstract Fluid getFlowing();

    @Shadow private static boolean canHoldSpecificFluid(BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) { throw new AssertionError(); }

    @Shadow private static boolean canHoldAnyFluid(BlockState state) { throw new AssertionError(); }

    @Shadow private static boolean canPassThroughWall(Direction to, BlockGetter level, BlockPos fromPos, BlockState from, BlockPos toPos, BlockState at) { throw new AssertionError(); }

    @Shadow protected abstract boolean isSourceBlockOfThisType(FluidState state);

    @Shadow protected abstract boolean isWaterHole(BlockGetter level, BlockPos top, BlockState topState, BlockPos below, BlockState belowState);

    @Unique
    private static boolean vantix$open(Direction to, BlockGetter level, BlockPos fromPos, BlockState from, BlockPos toPos, BlockState at) {
        int both = StateNotes.of(from) & StateNotes.of(at);
        return (both & StateNotes.OPEN) != 0 || canPassThroughWall(to, level, fromPos, from, toPos, at);
    }

    @WrapMethod(method = "getSpread")
    private Map<Direction, FluidState> vantix$spread(ServerLevel level, BlockPos pos, BlockState state, Operation<Map<Direction, FluidState>> game) {
        int far = getSlopeFindDistance(level);
        if (far > vantix$MID - 2 || !Peek.works(level)) return game.call(level, pos, state);
        int lowest = 1000;
        Map<Direction, FluidState> result = Maps.newEnumMap(Direction.class);
        Peek peek = new Peek(level);
        BlockState[] cells = null;
        byte[] holes = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(d);
            BlockState there = peek.at(next.getX(), next.getY(), next.getZ());
            FluidState fluid = there.getFluidState();
            if (isSourceBlockOfThisType(fluid) || !canHoldAnyFluid(there) || !vantix$open(d, level, pos, state, next, there)) continue;
            FluidState flows = getNewLiquid(level, next, there);
            if (!canHoldSpecificFluid(level, next, there, flows.getType())) continue;
            if (cells == null) {
                cells = new BlockState[vantix$W * vantix$W];
                // 0 not looked yet, 1 no hole, 2 a hole
                holes = new byte[vantix$W * vantix$W];
            }
            int away = vantix$away(level, peek, pos, d, cells, holes, Math.min(far, lowest));
            if (away < lowest) result.clear();
            if (away <= lowest) {
                if (fluid.canBeReplacedWith(level, next, flows.getType(), d)) result.put(d, flows);
                lowest = away;
            }
        }
        return result;
    }

    /** Steps from the block next to the start to the closest hole, or 1000 when there's none within reach. */
    @Unique
    private int vantix$away(ServerLevel level, Peek peek, BlockPos pos, Direction d, BlockState[] cells, byte[] holes, int far) {
        int start = (vantix$MID + d.getStepZ()) * vantix$W + vantix$MID + d.getStepX(), home = vantix$MID * vantix$W + vantix$MID;
        if (vantix$hole(level, peek, pos, start, cells, holes)) return 0;
        long[] seen = new long[vantix$W * vantix$W >> 6];
        seen[start >> 6] |= 1L << start;
        // a ring of radius n has at most 4n cells, and twice that waits here
        int[] line = new int[vantix$W * vantix$W];
        line[0] = start;
        int head = 0, tail = 1;
        Fluid flowing = getFlowing();
        for (int step = 1; step <= far; step++) {
            for (int end = tail; head < end; head++) {
                int c = line[head];
                BlockState from = vantix$cell(peek, pos, c, cells);
                BlockPos fromPos = null;
                for (Direction to : Direction.Plane.HORIZONTAL) {
                    int n = c + to.getStepX() + to.getStepZ() * vantix$W;
                    if (c == start && n == home || (seen[n >> 6] & 1L << n) != 0) continue;
                    BlockState at = vantix$cell(peek, pos, n, cells);
                    if (isSourceBlockOfThisType(at.getFluidState()) || !canHoldAnyFluid(at)) continue;
                    BlockPos p = vantix$place(pos, n);
                    if (fromPos == null) fromPos = vantix$place(pos, c);
                    if (!vantix$open(to, level, fromPos, from, p, at) || !canHoldSpecificFluid(level, p, at, flowing)) continue;
                    if (vantix$hole(level, peek, pos, n, cells, holes)) return step;
                    seen[n >> 6] |= 1L << n;
                    line[tail++] = n;
                }
            }
        }
        return 1000;
    }

    @Unique
    private static BlockPos vantix$place(BlockPos pos, int c) { return new BlockPos(pos.getX() + c % vantix$W - vantix$MID, pos.getY(), pos.getZ() + c / vantix$W - vantix$MID); }

    @Unique
    private static BlockState vantix$cell(Peek peek, BlockPos pos, int c, BlockState[] cells) {
        BlockState s = cells[c];
        if (s == null) cells[c] = s = peek.at(pos.getX() + c % vantix$W - vantix$MID, pos.getY(), pos.getZ() + c / vantix$W - vantix$MID);
        return s;
    }

    @Unique
    private boolean vantix$hole(ServerLevel level, Peek peek, BlockPos pos, int c, BlockState[] cells, byte[] holes) {
        if (holes[c] == 0) {
            BlockPos p = vantix$place(pos, c), below = p.below();
            holes[c] = (byte) (isWaterHole(level, p, vantix$cell(peek, pos, c, cells), below, peek.at(below.getX(), below.getY(), below.getZ())) ? 2 : 1);
        }
        return holes[c] == 2;
    }
}
