package vantix.memory;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.lang.ref.SoftReference;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Shapes of blocks that are equal are kept once. A block often holds on to its own copy as well, so an equal shape that isn't
 * the first one also gets the insides of the first.
 */
public final class ShapePool {
    /** What a shape is made of. */
    public interface Insides {
        DiscreteVoxelShape vantix$cells();
        VoxelShape @Nullable [] vantix$faces();
        void vantix$set(DiscreteVoxelShape cells, VoxelShape @Nullable [] faces);
    }

    /** A shape that also has its own list of edges for each axis. */
    public interface Edges {
        void vantix$edges(DoubleList x, DoubleList y, DoubleList z);
    }

    private static final Direction.Axis[] AXES = Direction.Axis.values();
    /** Only needed while the game goes through all blocks, so it may go when memory is short. */
    private static SoftReference<ShapePool> kept = new SoftReference<>(null);

    private final Map<VoxelShape, VoxelShape> seen = new IdentityHashMap<>();
    private final Map<VoxelShape, VoxelShape[]> sides = new IdentityHashMap<>();
    private final Map<Content, VoxelShape> shapes = new HashMap<>();
    private final Map<Content, DiscreteVoxelShape> cells = new HashMap<>();
    private final Map<DoubleList, DoubleList> edges = new HashMap<>();

    private static ShapePool pool() {
        ShapePool pool = kept.get();
        if (pool == null) kept = new SoftReference<>(pool = new ShapePool());
        return pool;
    }

    public static synchronized VoxelShape of(VoxelShape shape) { return pool().shape(shape); }

    /** The six sides of a shape from {@link #of}. */
    public static synchronized VoxelShape[] sides(VoxelShape shape, VoxelShape[] sides) {
        ShapePool pool = pool();
        VoxelShape[] same = pool.sides.get(shape);
        if (same != null && same.length == sides.length) return same;
        VoxelShape[] own = new VoxelShape[sides.length];
        for (int i = 0; i < own.length; i++) own[i] = pool.shape(sides[i]);
        VoxelShape[] faces = ((Insides) shape).vantix$faces();
        if (faces != null) for (int i = 0; i < faces.length; i++) if (faces[i] != null) faces[i] = pool.shape(faces[i]);
        pool.sides.put(shape, own);
        return own;
    }

    private VoxelShape shape(VoxelShape shape) {
        VoxelShape first = seen.get(shape);
        if (first != null) return first;
        String kind = shape.getClass().getName();
        // a kind of shape from another mod can hold more than what is compared here
        if (!kind.startsWith("net.minecraft.") && !kind.startsWith("net.caffeinemc.mods.lithium.")) return shape;
        Insides insides = (Insides) shape;
        DiscreteVoxelShape inner = insides.vantix$cells();
        if (!inner.getClass().getName().startsWith("net.minecraft.")) return shape;
        Content cellContent = new Content(inner, null);
        inner = cells.computeIfAbsent(cellContent, c -> insides.vantix$cells());
        first = shapes.putIfAbsent(new Content(insides.vantix$cells(), shape), shape);
        if (first == null) first = shape;
        VoxelShape[] faces = ((Insides) first).vantix$faces();
        if (faces == null) faces = insides.vantix$faces();
        if (faces == null) faces = new VoxelShape[6];
        ((Insides) first).vantix$set(inner, faces);
        insides.vantix$set(inner, faces);
        if (shape instanceof Edges own) {
            own.vantix$edges(edges(shape, Direction.Axis.X), edges(shape, Direction.Axis.Y), edges(shape, Direction.Axis.Z));
        }
        seen.put(shape, first);
        return first;
    }

    private DoubleList edges(VoxelShape shape, Direction.Axis axis) {
        DoubleList own = shape.getCoords(axis), same = edges.putIfAbsent(own, own);
        return same == null ? own : same;
    }

    /** Everything about a shape that the game can tell apart. */
    private static final class Content {
        private final Class<?> kind, cellKind;
        private final long[] numbers;
        private final int hash;

        Content(DiscreteVoxelShape cells, @Nullable VoxelShape shape) {
            kind = shape == null ? null : shape.getClass();
            cellKind = cells.getClass();
            int x = cells.getXSize(), y = cells.getYSize(), z = cells.getZSize(), at = 9, count = x * y * z;
            int filled = count + 63 >> 6;
            numbers = new long[at + filled + (shape == null ? 0 : x + y + z + 3)];
            for (Direction.Axis axis : AXES) {
                int i = axis.ordinal();
                numbers[i] = cells.getSize(axis);
                numbers[3 + i] = cells.firstFull(axis);
                numbers[6 + i] = cells.lastFull(axis);
            }
            int bit = 0;
            for (int i = 0; i < x; i++) for (int j = 0; j < y; j++) for (int k = 0; k < z; k++, bit++) {
                if (cells.isFull(i, j, k)) numbers[at + (bit >> 6)] |= 1L << bit;
            }
            at += filled;
            if (shape != null) for (Direction.Axis axis : AXES) {
                DoubleList edges = shape.getCoords(axis);
                for (int i = 0; i <= cells.getSize(axis); i++) numbers[at++] = Double.doubleToRawLongBits(edges.getDouble(i));
            }
            hash = 31 * (31 * Arrays.hashCode(numbers) + cellKind.hashCode()) + (kind == null ? 0 : kind.hashCode());
        }

        @Override public int hashCode() { return hash; }

        @Override public boolean equals(Object o) {
            return o instanceof Content c && c.hash == hash && c.kind == kind && c.cellKind == cellKind && Arrays.equals(c.numbers, numbers);
        }
    }
}
