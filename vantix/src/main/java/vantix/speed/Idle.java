package vantix.speed;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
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

import java.util.ArrayList;
import java.util.List;

/**
 * A hopper that found nothing to move, together with all it looked at. For as long as none of that is any different it
 * won't find anything the next time either.
 */
public final class Idle {
    private final BlockState self;
    private final int stamp;
    private final End to, from;
    private @Nullable HopperBlockEntity asleep;
    private int calm;

    /** Who waits for something to happen, by place. */
    public static final class Watch extends Long2ObjectOpenHashMap<List<Idle>> {
        void add(long place, Idle who) { computeIfAbsent(place, k -> new ArrayList<>(2)).add(who); }

        void remove(long place, Idle who) {
            List<Idle> l = get(place);
            if (l != null && l.remove(who) && l.isEmpty()) remove(place);
        }

        public void wake(long place) {
            List<Idle> l = get(place);
            if (l != null) Idle.wake(l);
        }
    }

    public static void wake(List<Idle> all) {
        // waking takes it out of the list
        for (Idle i : all.toArray(new Idle[0])) i.wake();
    }

    private void wake() {
        if (asleep != null) ((Rests) asleep).vantix$wake();
    }

    /** Lets the hopper sleep after a few turns without anything new. */
    public void settle(Level level, HopperBlockEntity hopper) {
        if (++calm < 8 || asleep != null) return;
        asleep = hopper;
        to.watch(this, level, true);
        from.watch(this, level, true);
        ((Rests) hopper).vantix$rest();
    }

    /** The hopper is awake again. */
    public void awake(Level level) {
        if (asleep == null) return;
        asleep = null;
        calm = 0;
        to.watch(this, level, false);
        from.watch(this, level, false);
    }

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

        void watch(Idle who, Level level, boolean on) {
            if (one != null) {
                if (on) ((Rests) one).vantix$watch(who);
                else ((Rests) one).vantix$unwatch(who);
                if (two != null && on) ((Rests) two).vantix$watch(who);
                else if (two != null) ((Rests) two).vantix$unwatch(who);
                return;
            }
            Watch blocks = ((Watched) level).vantix$blocks();
            if (on) blocks.add(at.asLong(), who);
            else blocks.remove(at.asLong(), who);
            // the parts of the world where the game looks for entities that may be in the box
            Watch parts = ((Nearby) level).vantix$crowd().parts;
            for (int x = SectionPos.posToSectionCoord(around.minX - 2), x1 = SectionPos.posToSectionCoord(around.maxX + 2); x <= x1; x++) {
                for (int z = SectionPos.posToSectionCoord(around.minZ - 2), z1 = SectionPos.posToSectionCoord(around.maxZ + 2); z <= z1; z++) {
                    for (int y = SectionPos.posToSectionCoord(around.minY - 4), y1 = SectionPos.posToSectionCoord(around.maxY); y <= y1; y++) {
                        if (on) parts.add(SectionPos.asLong(x, y, z), who);
                        else parts.remove(SectionPos.asLong(x, y, z), who);
                    }
                }
            }
        }

        boolean same(Level level) {
            // what holds items knows its own block
            if (one != null) return one.getBlockState() == state && !one.isRemoved() && (two == null || !two.isRemoved()) && stamps(one, two) == stamp;
            if (level.getBlockState(at) != state) return false;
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
