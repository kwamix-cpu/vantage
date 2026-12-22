package vantix.speed;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Which blocks an explosion breaks. The game sends out 1352 rays that mostly go through the same few blocks near the
 * middle; here each block is looked at once and what it takes from a ray is kept in a small cube.
 */
public final class Blast {
    private Blast() {}

    /** How far each ray goes in one step, in the game's order. */
    private static final double[] STEPS = new double[1352 * 3];

    static {
        int n = 0;
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    if (x != 0 && x != 15 && y != 0 && y != 15 && z != 0 && z != 15) continue;
                    double dx = x / 15.0F * 2.0F - 1.0F, dy = y / 15.0F * 2.0F - 1.0F, dz = z / 15.0F * 2.0F - 1.0F;
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    STEPS[n++] = dx / d * 0.3F;
                    STEPS[n++] = dy / d * 0.3F;
                    STEPS[n++] = dz / d * 0.3F;
                }
            }
        }
    }

    /** Bigger ones are left to the game. */
    public static final float BIGGEST = 10;

    private static final byte SEEN = 1, OUT = 2, BROKEN = 4;

    public static List<BlockPos> find(Explosion who, ServerLevel level, ExplosionDamageCalculator rules, Vec3 middle, float radius) {
        // a ray can't get further than this, as each step takes at least 0.225 of at most 1.3 times the radius
        int reach = Mth.ceil(radius * 1.3F / 0.225F * 0.3F) + 1, size = reach * 2 + 1;
        int lx = Mth.floor(middle.x) - reach, ly = Mth.floor(middle.y) - reach, lz = Mth.floor(middle.z) - reach;
        float[] takes = new float[size * size * size];
        byte[] notes = new byte[takes.length];
        Peek peek = new Peek(level);
        Set<BlockPos> broken = new HashSet<>();
        for (int r = 0; r < STEPS.length; r += 3) {
            float power = radius * (0.7F + level.getRandom().nextFloat() * 0.6F);
            double x = middle.x, y = middle.y, z = middle.z, dx = STEPS[r], dy = STEPS[r + 1], dz = STEPS[r + 2];
            while (power > 0.0F) {
                int bx = Mth.floor(x), by = Mth.floor(y), bz = Mth.floor(z);
                int i = ((by - ly) * size + bz - lz) * size + bx - lx;
                int note = notes[i];
                if (note == 0) {
                    BlockPos at = new BlockPos(bx, by, bz);
                    BlockState s = peek.at(bx, by, bz);
                    note = SEEN;
                    if (!level.isInWorldBounds(at)) note |= OUT;
                    else {
                        Optional<Float> hard = rules.getBlockExplosionResistance(who, level, at, s, s.getFluidState());
                        if (hard.isPresent()) takes[i] = (hard.get() + 0.3F) * 0.3F;
                    }
                    notes[i] = (byte) note;
                }
                if ((note & OUT) != 0) break;
                power -= takes[i];
                if (power > 0.0F && (note & BROKEN) == 0) {
                    BlockPos at = new BlockPos(bx, by, bz);
                    if (rules.shouldBlockExplode(who, level, at, peek.at(bx, by, bz), power)) {
                        broken.add(at);
                        notes[i] |= BROKEN;
                    }
                }
                x += dx;
                y += dy;
                z += dz;
                power -= 0.22500001F;
            }
        }
        return new ObjectArrayList<>(broken);
    }
}
