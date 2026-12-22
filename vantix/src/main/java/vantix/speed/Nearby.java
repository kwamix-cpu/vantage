package vantix.speed;

import net.minecraft.world.phys.AABB;

public interface Nearby {
    /** Whether an entity of this kind, from {@link SolidCount}, may be near this box. */
    boolean vantix$any(AABB box, int kind);

    Crowd vantix$crowd();
}
