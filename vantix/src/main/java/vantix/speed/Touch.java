package vantix.speed;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Whether a block's shape and a box have room in common, with the game's own tolerance and without making new shapes. */
public final class Touch {
    private Touch() {}

    private static final double E = 1.0E-7;

    public static boolean touches(VoxelShape shape, int x, int y, int z, AABB box) {
        // the game makes no shape of a box this thin
        if (box.maxX - box.minX < E || box.maxY - box.minY < E || box.maxZ - box.minZ < E) return false;
        DoubleList xs = shape.getCoords(Direction.Axis.X), ys = shape.getCoords(Direction.Axis.Y), zs = shape.getCoords(Direction.Axis.Z);
        int nx = xs.size() - 1, ny = ys.size() - 1, nz = zs.size() - 1;
        if (!spans(xs.getDouble(0) + x, xs.getDouble(nx) + x, box.minX, box.maxX) || !spans(ys.getDouble(0) + y, ys.getDouble(ny) + y, box.minY, box.maxY)
                || !spans(zs.getDouble(0) + z, zs.getDouble(nz) + z, box.minZ, box.maxZ)) return false;
        if (nx == 1 && ny == 1 && nz == 1) return true;
        return Shapes.joinIsNotEmpty(shape.move(x, y, z), Shapes.create(box), BooleanOp.AND);
    }

    /** Whether a0 to a1 and b0 to b1 share more than the tolerance; the comparisons are the ones the game ends up making. */
    static boolean spans(double a0, double a1, double b0, double b1) {
        double from;
        if (a0 < b0 + E) {
            if (a1 < b0 + E) return false;
            from = b0;
        } else {
            if (!(a0 < b1 + E)) return false;
            from = a0;
        }
        double to = a1 < b1 + E ? a1 : b1;
        return !(from >= to - E);
    }
}
