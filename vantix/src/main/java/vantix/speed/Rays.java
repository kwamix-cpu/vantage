package vantix.speed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Follows a line through the world to the first block in its way, passing over air without asking it for its shape. */
public final class Rays {
    private Rays() {}

    public static BlockHitResult clip(Level level, ClipContext c) {
        Vec3 from = c.getFrom(), to = c.getTo();
        BlockHitResult hit = from.equals(to) ? null : walk(level, c, from, to);
        if (hit != null) return hit;
        Vec3 back = from.subtract(to);
        return BlockHitResult.miss(to, Direction.getApproximateNearest(back.x, back.y, back.z), BlockPos.containing(to));
    }

    private static @Nullable BlockHitResult walk(Level level, ClipContext c, Vec3 from, Vec3 to) {
        double fx = Mth.lerp(-1.0E-7, from.x, to.x), fy = Mth.lerp(-1.0E-7, from.y, to.y), fz = Mth.lerp(-1.0E-7, from.z, to.z);
        double dx = Mth.lerp(-1.0E-7, to.x, from.x) - fx, dy = Mth.lerp(-1.0E-7, to.y, from.y) - fy, dz = Mth.lerp(-1.0E-7, to.z, from.z) - fz;
        int x = Mth.floor(fx), y = Mth.floor(fy), z = Mth.floor(fz);
        Peek peek = new Peek(level);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        BlockState s = peek.at(x, y, z);
        BlockHitResult hit = s.isAir() ? null : test(level, c, from, to, s, at.set(x, y, z));
        if (hit != null) return hit;
        int sx = Mth.sign(dx), sy = Mth.sign(dy), sz = Mth.sign(dz);
        double ax = sx == 0 ? Double.MAX_VALUE : sx / dx, ay = sy == 0 ? Double.MAX_VALUE : sy / dy, az = sz == 0 ? Double.MAX_VALUE : sz / dz;
        double tx = ax * (sx > 0 ? 1.0 - Mth.frac(fx) : Mth.frac(fx));
        double ty = ay * (sy > 0 ? 1.0 - Mth.frac(fy) : Mth.frac(fy));
        double tz = az * (sz > 0 ? 1.0 - Mth.frac(fz) : Mth.frac(fz));
        while (tx <= 1.0 || ty <= 1.0 || tz <= 1.0) {
            if (tx < ty) {
                if (tx < tz) {
                    x += sx;
                    tx += ax;
                } else {
                    z += sz;
                    tz += az;
                }
            } else if (ty < tz) {
                y += sy;
                ty += ay;
            } else {
                z += sz;
                tz += az;
            }
            s = peek.at(x, y, z);
            if (s.isAir()) continue;
            hit = test(level, c, from, to, s, at.set(x, y, z));
            if (hit != null) return hit;
        }
        return null;
    }

    private static @Nullable BlockHitResult test(Level level, ClipContext c, Vec3 from, Vec3 to, BlockState s, BlockPos at) {
        BlockHitResult block = level.clipWithInteractionOverride(from, to, at, c.getBlockShape(s, level, at), s);
        BlockHitResult fluid = s.getFluidState().isEmpty() ? null : c.getFluidShape(s.getFluidState(), level, at).clip(from, to, at);
        if (fluid == null) return block;
        if (block == null) return fluid;
        return from.distanceToSqr(block.getLocation()) <= from.distanceToSqr(fluid.getLocation()) ? block : fluid;
    }
}
