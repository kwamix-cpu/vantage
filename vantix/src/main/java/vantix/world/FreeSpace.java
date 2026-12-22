package vantix.world;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * The room a village or other structure still has to grow in: one box, less the boxes of the pieces that are there. The
 * game cuts each piece out of one shape that gets more complicated every time; whether a piece fits is just a matter of
 * whether it touches one of the boxes.
 */
public final class FreeSpace extends VoxelShape {
    private static final DiscreteVoxelShape FULL = new BitSetDiscreteVoxelShape(1, 1, 1);

    static { FULL.fill(0, 0, 0); }

    private final AABB whole;
    /** What the game made before the first piece here was added, when that isn't just a box. */
    private final @Nullable VoxelShape before;
    /** Six numbers for each piece. */
    private double[] taken = new double[6 * 8];
    private int size;

    public FreeSpace(AABB whole) { this(whole, null); }

    private FreeSpace(AABB whole, @Nullable VoxelShape before) {
        super(FULL);
        this.whole = whole;
        this.before = before;
    }

    @Override
    public DoubleList getCoords(Direction.Axis axis) { return DoubleArrayList.wrap(new double[]{whole.min(axis), whole.max(axis)}); }

    /** Whether all of the box is still free. */
    public static boolean fits(VoxelShape free, FreeSpace piece) {
        AABB p = piece.whole;
        if (!(free instanceof FreeSpace f)) return !Shapes.joinIsNotEmpty(free, Shapes.create(p), BooleanOp.ONLY_SECOND);
        AABB w = f.whole;
        if (p.minX < w.minX || p.minY < w.minY || p.minZ < w.minZ || p.maxX > w.maxX || p.maxY > w.maxY || p.maxZ > w.maxZ) return false;
        double[] t = f.taken;
        for (int i = 0; i < f.size; i += 6) {
            if (p.minX < t[i + 3] && p.maxX > t[i] && p.minZ < t[i + 5] && p.maxZ > t[i + 2] && p.minY < t[i + 4] && p.maxY > t[i + 1]) return false;
        }
        return f.before == null || !Shapes.joinIsNotEmpty(f.before, Shapes.create(p), BooleanOp.ONLY_SECOND);
    }

    public static FreeSpace take(VoxelShape free, FreeSpace piece) {
        FreeSpace f = free instanceof FreeSpace own ? own : new FreeSpace(free.isEmpty() ? new AABB(0, 0, 0, 0, 0, 0) : free.bounds(), free);
        if (f.size == f.taken.length) f.taken = Arrays.copyOf(f.taken, f.size * 2);
        AABB p = piece.whole;
        double[] t = f.taken;
        t[f.size++] = p.minX; t[f.size++] = p.minY; t[f.size++] = p.minZ;
        t[f.size++] = p.maxX; t[f.size++] = p.maxY; t[f.size++] = p.maxZ;
        return f;
    }
}
