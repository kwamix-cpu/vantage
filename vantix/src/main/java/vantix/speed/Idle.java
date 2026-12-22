package vantix.speed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * A hopper that found nothing to move, together with all it looked at. For as long as none of that is any different it
 * won't find anything the next time either.
 */
public final class Idle {
    private final BlockState self;
    private final int stamp;
    private final End to, from;

    private Idle(BlockState self, int stamp, End to, End from) {
        this.self = self;
        this.stamp = stamp;
        this.to = to;
        this.from = from;
    }

    /** One side of the hopper: a block, and what it holds when it holds something. */
    private record End(BlockPos at, BlockState state, @Nullable BlockEntity one, @Nullable BlockEntity two, int stamp, AABB around, boolean items) {
        static @Nullable End of(Level level, BlockPos at, boolean above) {
            BlockState s = level.getBlockState(at);
            BlockEntity one = null, two = null;
            if (s.hasBlockEntity()) {
                one = level.getBlockEntity(at);
                if (one == null || !known(one)) return null;
                if (s.getBlock() instanceof ChestBlock && s.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                    two = level.getBlockEntity(at.relative(ChestBlock.getConnectedDirection(s)));
                    if (two == null || !known(two)) return null;
                }
            } else if (s.getBlock() instanceof WorldlyContainerHolder || !s.getBlock().getClass().getName().startsWith("net.minecraft.")) {
                return null;
            }
            // dropped items lie up to a block higher than where it looks for a container
            AABB around = new AABB(at.getX(), at.getY() - (above ? 1 : 0), at.getZ(), at.getX() + 1, at.getY() + 1, at.getZ() + 1);
            return new End(at.immutable(), s, one, two, stamps(one, two), around, above && one == null);
        }

        private static boolean known(BlockEntity b) {
            return (b instanceof ChestBlockEntity || b instanceof HopperBlockEntity || b instanceof BarrelBlockEntity || b instanceof DispenserBlockEntity || b instanceof ShulkerBoxBlockEntity)
                    && b.getClass().getName().startsWith("net.minecraft.");
        }

        private static int stamps(@Nullable BlockEntity one, @Nullable BlockEntity two) {
            return (one == null ? 0 : ((Stamped) one).vantix$stamp()) + (two == null ? 0 : ((Stamped) two).vantix$stamp());
        }

        boolean same(Level level) {
            if (one != null && (one.isRemoved() || two != null && two.isRemoved() || stamps(one, two) != stamp)) return false;
            if (level.getBlockState(at) != state) return false;
            if (one != null) return true;
            Nearby n = (Nearby) level;
            return !n.vantix$any(around, SolidCount.HOLDERS) && (!items || !n.vantix$any(around, SolidCount.ITEMS));
        }
    }

    /** Whether nothing changed since. */
    public boolean still(Level level, HopperBlockEntity hopper, BlockState state) {
        return state == self && ((Stamped) hopper).vantix$stamp() == stamp && to.same(level) && from.same(level);
    }

    /** Null when it can't be told whether something changes. */
    public static @Nullable Idle of(Level level, BlockPos at, HopperBlockEntity hopper, BlockState state) {
        Direction facing = state.getValue(HopperBlock.FACING);
        End to = End.of(level, at.relative(facing), false);
        if (to == null) return null;
        End from = End.of(level, at.above(), true);
        return from == null ? null : new Idle(state, ((Stamped) hopper).vantix$stamp(), to, from);
    }

    /** All stamps an attempt could have changed, to tell a quiet one. */
    public boolean quiet(Idle before) { return stamp == before.stamp && to.stamp == before.to.stamp && from.stamp == before.from.stamp; }
}
