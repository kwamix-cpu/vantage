package vantix.draw;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import vantix.compat.Mc;

/**
 * Where a moving mob's box is in this frame. The game draws mobs between the last two ticks but, before 26.3, asked whether
 * they're in view with the box of the newest tick, so fast ones blinked at the edge of the screen.
 */
public final class Between {
    private static final AABB BOX = new AABB(0, 0, 0, 0, 0, 0);

    private Between() {}

    /** Whether the drawn place differs from where the entity is. On the first tick the old place isn't filled in yet. */
    private static boolean moved(Entity e) {
        return !Mc.BOXES_FOLLOW && e.tickCount > 0 && (e.xOld != e.getX() || e.yOld != e.getY() || e.zOld != e.getZ());
    }

    /** How far through the tick this frame is, for this entity. */
    private static double part(Entity e) {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(!e.level().tickRateManager().isEntityFrozen(e));
    }

    /** The box moved to where the entity is drawn. */
    public static AABB at(Entity e, AABB box) {
        if (!moved(e)) return box;
        double left = 1 - part(e);
        return box.move((e.xOld - e.getX()) * left, (e.yOld - e.getY()) * left, (e.zOld - e.getZ()) * left);
    }

    /** The same, grown by {@code by} on every side, in one box that's used again. Only for the render thread, and only until the next call. */
    public static AABB grown(Entity e, AABB box, double by) {
        double x = 0, y = 0, z = 0;
        if (moved(e)) {
            double left = 1 - part(e);
            x = (e.xOld - e.getX()) * left;
            y = (e.yOld - e.getY()) * left;
            z = (e.zOld - e.getZ()) * left;
        }
        AABB out = BOX;
        out.minX = box.minX + x - by;
        out.minY = box.minY + y - by;
        out.minZ = box.minZ + z - by;
        out.maxX = box.maxX + x + by;
        out.maxY = box.maxY + y + by;
        out.maxZ = box.maxZ + z + by;
        return out;
    }
}
