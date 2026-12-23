package vantix.perf;

import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** On block entities, with Entity Culling: how much room this one takes up, if that never changes. */
public interface KnownBox {
    @Nullable AABB vantix$box();

    void vantix$box(AABB box);
}
