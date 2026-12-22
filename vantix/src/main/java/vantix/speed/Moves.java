package vantix.speed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** How far something can move before it bumps into blocks, and what it stands on. */
public final class Moves {
    private Moves() {}

    private static final double E = 1.0E-7;

    /** Null when the game has to work it out. */
    public static @Nullable Vec3 slide(@Nullable Entity who, Vec3 move, AABB box, Level level, List<VoxelShape> others) {
        AABB reach = box.expandTowards(move);
        Cells cells = Cells.of(level, who == null ? CollisionContext.empty() : CollisionContext.of(who), reach);
        if (cells == null) return null;
        WorldBorder border = level.getWorldBorder();
        VoxelShape edge = who != null && border.isInsideCloseToBorder(who, reach) ? border.getCollisionShape() : null;
        // full blocks are three numbers each; the rest are the game's shapes, in the order they were found
        int n = 0;
        int[] full = null;
        VoxelShape[] odd = null;
        while (cells.next()) {
            if (full == null) full = new int[12];
            else if (n * 3 == full.length) full = Arrays.copyOf(full, n * 6);
            full[n * 3] = cells.x();
            full[n * 3 + 1] = cells.y();
            full[n * 3 + 2] = cells.z();
            if (cells.shape() != Shapes.block()) {
                if (odd == null || odd.length <= n) odd = odd == null ? new VoxelShape[Math.max(4, n + 1)] : Arrays.copyOf(odd, n * 2 + 1);
                odd[n] = cells.shape().move(cells.x(), cells.y(), cells.z());
            }
            n++;
        }
        if (n == 0 && edge == null && others.isEmpty()) return move;
        double dx = move.x, dy = move.y, dz = move.z;
        double gx = 0, gy = 0, gz = 0;
        if (dy != 0) {
            gy = along(1, box, dy, others, edge, full, odd, n);
            box = box.move(0, gy, 0);
        }
        boolean xFirst = !(Math.abs(dx) < Math.abs(dz));
        for (int i = 0; i < 2; i++) {
            if (xFirst == (i == 0)) {
                if (dx == 0) continue;
                gx = along(0, box, dx, others, edge, full, odd, n);
                if (i == 0) box = box.move(gx, 0, 0);
            } else {
                if (dz == 0) continue;
                gz = along(2, box, dz, others, edge, full, odd, n);
                if (i == 0) box = box.move(0, 0, gz);
            }
        }
        return new Vec3(gx, gy, gz);
    }

    private static final Direction.Axis[] AXES = {Direction.Axis.X, Direction.Axis.Y, Direction.Axis.Z};

    private static double along(int axis, AABB box, double far, List<VoxelShape> others, @Nullable VoxelShape edge, int @Nullable [] full, VoxelShape @Nullable [] odd, int n) {
        for (int i = 0, k = others.size(); i < k; i++) {
            if (Math.abs(far) < E) return 0;
            far = others.get(i).collide(AXES[axis], box, far);
        }
        if (edge != null) {
            if (Math.abs(far) < E) return 0;
            far = edge.collide(AXES[axis], box, far);
        }
        for (int i = 0; i < n; i++) {
            if (Math.abs(far) < E) return 0;
            VoxelShape s = odd != null && i < odd.length ? odd[i] : null;
            if (s != null) {
                far = s.collide(AXES[axis], box, far);
                continue;
            }
            int x = full[i * 3], y = full[i * 3 + 1], z = full[i * 3 + 2];
            // beside it in the other two directions, or it isn't in the way
            if (axis != 0 && !(box.minX + E < x + 1.0 && box.maxX - E >= x)) continue;
            if (axis != 1 && !(box.minY + E < y + 1.0 && box.maxY - E >= y)) continue;
            if (axis != 2 && !(box.minZ + E < z + 1.0 && box.maxZ - E >= z)) continue;
            double low = axis == 0 ? x : axis == 1 ? y : z;
            if (far > 0) {
                double max = axis == 0 ? box.maxX : axis == 1 ? box.maxY : box.maxZ;
                if (max - E < low) {
                    double gap = low - max;
                    if (gap >= -E) far = Math.min(far, gap);
                }
            } else {
                double min = axis == 0 ? box.minX : axis == 1 ? box.minY : box.minZ;
                if (min + E >= low + 1.0) {
                    double gap = low + 1.0 - min;
                    if (gap <= E) far = Math.max(far, gap);
                }
            }
        }
        return far;
    }

    /** The block under it that is closest to its middle. */
    public static Optional<BlockPos> support(Cells cells, Vec3 middle) {
        boolean any = false;
        int bx = 0, by = 0, bz = 0;
        double best = Double.MAX_VALUE;
        while (cells.next()) {
            int x = cells.x(), y = cells.y(), z = cells.z();
            double d = cells.pos().distToCenterSqr(middle);
            if (d < best || d == best && (!any || later(x, y, z, bx, by, bz))) {
                any = true;
                bx = x;
                by = y;
                bz = z;
                best = d;
            }
        }
        return any ? Optional.of(new BlockPos(bx, by, bz)) : Optional.empty();
    }

    /** The game's order for blocks that are as close as each other: by y, z, then x. */
    private static boolean later(int x, int y, int z, int bx, int by, int bz) {
        return y != by ? y > by : z != bz ? z > bz : x > bx;
    }
}
