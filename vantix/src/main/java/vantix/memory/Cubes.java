package vantix.memory;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** The boxes mob models are made of. Many models have the very same ones, and those are only kept once. */
public final class Cubes {
    private Cubes() {}

    /** Everything a box is made from, numbers as their exact bits. */
    public record Box(int u, int v, float x, float y, float z, float width, float height, float depth, float growX, float growY, float growZ,
                      boolean mirror, float textureWidth, float textureHeight, int faces) {}

    private static final Map<Box, WeakReference<ModelPart.Cube>> KNOWN = new ConcurrentHashMap<>();
    private static volatile int sweepAt = 4096;

    public static int faces(Set<Direction> faces) {
        int bits = 0;
        for (Direction face : faces) bits |= 1 << face.ordinal();
        return bits;
    }

    public static ModelPart.Cube of(Box box, Supplier<ModelPart.Cube> make) {
        WeakReference<ModelPart.Cube> known = KNOWN.get(box);
        ModelPart.Cube cube = known == null ? null : known.get();
        if (cube != null) return cube;
        cube = make.get();
        KNOWN.put(box, new WeakReference<>(cube));
        if (KNOWN.size() > sweepAt) {
            KNOWN.values().removeIf(old -> old.get() == null);
            sweepAt = Math.max(4096, KNOWN.size() * 2);
        }
        return cube;
    }
}
