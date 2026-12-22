package vantix.speed;

import net.minecraft.world.phys.AABB;

public interface SolidEntities {
    /** Whether an entity of this kind, from {@link SolidCount}, may be near this box. */
    boolean vantix$near(AABB box, int kind);

    Crowd vantix$crowd();

    /** Adds all that who can push around, in the game's order. False when the game has to do it. */
    boolean vantix$pushable(net.minecraft.world.entity.Entity who, AABB box, java.util.List<net.minecraft.world.entity.Entity> to);
}
