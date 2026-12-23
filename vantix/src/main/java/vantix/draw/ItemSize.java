package vantix.draw;

import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.Supplier;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * How big an item on the ground is, which says how high it floats. The game turns every corner of its model in every frame to find out, twice.
 * The size only depends on the model and how it's held, so it's kept for each model.
 */
public final class ItemSize {
    private static final int MOST = 4096;
    private static final Reference2ObjectOpenHashMap<Object, Known> KNOWN = new Reference2ObjectOpenHashMap<>();

    private record Known(Object held, Matrix4f turned, boolean left, AABB size) {}

    private ItemSize() {}

    /** @param turned how the model itself is turned, or null if this version has no such thing */
    public static AABB of(Object layer, Object corners, Object held, Matrix4f turned, boolean left, Supplier<AABB> measure) {
        if (!RenderSystem.isOnRenderThread() || !plain(layer)) return measure.get();
        Known k = KNOWN.get(corners);
        if (k != null && k.held == held && k.left == left && (turned == null || turned.equals(k.turned))) return k.size;
        AABB size = measure.get();
        // models of packs that were changed since are let go this way
        if (KNOWN.size() >= MOST) KNOWN.clear();
        KNOWN.put(corners, new Known(held, turned == null ? null : new Matrix4f(turned), left, size));
        return size;
    }

    /** Fabric lets mods add their own corners to an item, which can change from one frame to the next. */
    private static boolean plain(Object layer) {
        Extra extra = EXTRA.get(layer.getClass());
        if (extra.mesh == null) return !extra.unknown;
        try {
            Object mesh = (Object) extra.mesh.invokeExact(layer);
            return mesh == null || (int) extra.size.invokeExact(mesh) == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    private record Extra(MethodHandle mesh, MethodHandle size, boolean unknown) {}

    private static final ClassValue<Extra> EXTRA = new ClassValue<>() {
        @Override
        protected Extra computeValue(Class<?> type) {
            boolean some = false;
            for (var m : type.getMethods()) {
                if (!m.getName().equals("fabric_getMutableMesh") || m.getParameterCount() > 0) continue;
                try {
                    var size = m.getReturnType().getMethod("size");
                    return new Extra(MethodHandles.lookup().unreflect(m).asType(MethodType.methodType(Object.class, Object.class)),
                        MethodHandles.lookup().unreflect(size).asType(MethodType.methodType(int.class, Object.class)), false);
                } catch (ReflectiveOperationException e) {
                    some = true;
                }
            }
            for (var m : type.getMethods()) if (m.getName().startsWith("fabric_") || m.getReturnType().getName().startsWith("net.fabricmc.fabric.api.renderer")) some = true;
            return new Extra(null, null, some);
        }
    };
}
