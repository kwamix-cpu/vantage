package vantix.speed;

import net.minecraft.world.phys.AABB;

public interface SolidEntities {
    /** Whether an entity that can be bumped into may be near this box. */
    boolean vantix$solidNear(AABB box);
}
