package vantage.tweaks;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static vantage.config.Prefs.Tweaks.*;

/**
 * Vantage's own hitboxes, in place of the F3 + B ones or on all the time. The idea comes from Polyfrost's PolyHitbox;
 * written for Vantage. They're drawn where the game draws its own, so walls hide them just the same.
 */
public final class Hitboxes {
    private static final double DASH = 0.16;

    private Hitboxes() {}

    /** Whether hitboxes are drawn without F3 + B. */
    public static boolean always() { return HITBOX.on() && HITBOX_ALWAYS.on(); }

    /** Draws an entity's hitbox. False leaves it to the game. */
    public static boolean draw(Entity e, float partial) {
        if (!HITBOX.on()) return false;
        Minecraft mc = Minecraft.getInstance();
        boolean target = e == mc.crosshairPickEntity;
        if (HITBOX_ONLY_TARGET.on() && !target || !wanted(e)) return true;
        if (HITBOX_RANGE.i() > 0 && mc.player != null && mc.player.distanceToSqr(e) > HITBOX_RANGE.i() * HITBOX_RANGE.i()) return true;

        Vec3 at = e.getPosition(partial);
        AABB box = e.getBoundingBox().move(at.subtract(e.position()));
        int color = target ? HITBOX_TARGET.argb()
                : HITBOX_HURT_ON.on() && e instanceof LivingEntity l && l.hurtTime > 0 ? HITBOX_HURT.argb() : HITBOX_COLOR.argb();
        float width = HITBOX_WIDTH.i() / 10f;
        int fill = vantage.ui.Theme.tint(color, Math.round(HITBOX_FILL.i() * 2.55f));
        if (HITBOX_STYLE.i() == 0) {
            Gizmos.cuboid(box, HITBOX_FILL.i() > 0 ? GizmoStyle.strokeAndFill(color, width, fill) : GizmoStyle.stroke(color, width));
        } else {
            if (HITBOX_FILL.i() > 0) Gizmos.cuboid(box, GizmoStyle.fill(fill));
            edges(box, color, width, HITBOX_STYLE.i() == 2);
        }
        if (!(e instanceof LivingEntity)) return true;
        double eye = box.minY + e.getEyeHeight();
        if (HITBOX_EYE_LINE.on())
            Gizmos.cuboid(new AABB(box.minX, eye - 0.01, box.minZ, box.maxX, eye + 0.01, box.maxZ), GizmoStyle.stroke(HITBOX_EYES.argb(), width));
        if (HITBOX_LOOK_LINE.on()) {
            Vec3 from = at.add(0, e.getEyeHeight(), 0);
            Gizmos.arrow(from, from.add(e.getViewVector(partial).scale(2)), HITBOX_LOOK.argb(), width);
        }
        return true;
    }

    private static boolean wanted(Entity e) {
        if (e instanceof Player) return HITBOX_PLAYERS.on();
        if (e instanceof LivingEntity) return HITBOX_MOBS.on();
        if (e instanceof EndCrystal) return HITBOX_CRYSTALS.on();
        if (e instanceof Projectile) return HITBOX_THROWN.on();
        return HITBOX_OTHER.on();
    }

    /** The box's twelve edges as dashes, or only their ends. */
    private static void edges(AABB b, int color, float width, boolean corners) {
        double[] x = {b.minX, b.maxX}, y = {b.minY, b.maxY}, z = {b.minZ, b.maxZ};
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                edge(new Vec3(x[0], y[i], z[j]), new Vec3(x[1], y[i], z[j]), color, width, corners);
                edge(new Vec3(x[i], y[0], z[j]), new Vec3(x[i], y[1], z[j]), color, width, corners);
                edge(new Vec3(x[i], y[j], z[0]), new Vec3(x[i], y[j], z[1]), color, width, corners);
            }
        }
    }

    private static void edge(Vec3 a, Vec3 b, int color, float width, boolean corners) {
        if (corners) {
            Gizmos.line(a, a.lerp(b, 0.25), color, width);
            Gizmos.line(b, b.lerp(a, 0.25), color, width);
            return;
        }
        // an odd number of equal pieces with every other one drawn, so there's a dash in each corner
        int pieces = dashes(a.distanceTo(b));
        for (int i = 0; i < pieces; i += 2) Gizmos.line(a.lerp(b, i / (double) pieces), a.lerp(b, (i + 1) / (double) pieces), color, width);
    }

    static int dashes(double length) { return Math.max(3, Math.min(15, (int) Math.round(length / DASH) | 1)); }
}
