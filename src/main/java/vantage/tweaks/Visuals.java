package vantage.tweaks;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.AxisAngle4f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import vantage.config.Extras.Hand;
import vantage.config.Extras.Light;
import vantage.config.Extras.Overlays;
import vantage.config.Extras.Shake;
import vantage.config.Extras.World;
import vantage.config.IntOption;

/** What the light, screen overlay, world and held item settings change; the mixins only ask here. */
public final class Visuals {
    private Visuals() {}

    // ------------------------------------------------------------------ light

    private static float bright;
    private static long brightAt;

    /** Fullbright's strength right now (0..1), with its fade. */
    public static float fullbright() {
        float want = Light.FULLBRIGHT.on() ? Light.STRENGTH.pct() : 0;
        long now = System.nanoTime();
        float step = Light.FADE.on() ? (now - brightAt) / 0.4e9f : 1;
        brightAt = now;
        bright = bright < want ? Math.min(want, bright + step) : Math.max(want, bright - step);
        return bright;
    }

    /** Night vision's strength as the game has it, made steady and scaled. */
    public static float nightVision(float game) {
        return (Light.NO_FLASH.on() ? 1f : game) * Light.NIGHT_VISION.pct();
    }

    // ------------------------------------------------------------------ view shake

    /**
     * Lets the game shake {@code pose}, then keeps only this much of it: nothing at 0, the game's own at 1. A shake is a small
     * shift and a turn, so the shift is scaled and the turn goes that far along the same way.
     */
    public static void shake(PoseStack pose, IntOption strength, Runnable game) {
        float k = strength.pct();
        if (strength != Shake.HAND_BOB && strength != Shake.HAND_HURT) k = Zoom.steady(k);
        if (k <= 0) return;
        if (k == 1) { game.run(); return; }
        pose.pushPose();
        Matrix4f change;
        try {
            Matrix4f before = new Matrix4f(pose.last().pose());
            game.run();
            change = before.invert().mul(pose.last().pose());
        } finally {
            pose.popPose();
        }
        Vector3f shift = change.getTranslation(new Vector3f());
        AxisAngle4f turn = new AxisAngle4f(change.getUnnormalizedRotation(new Quaternionf()));
        // the short way round, so a small tilt stays a small tilt
        float angle = turn.angle > Math.PI ? turn.angle - (float) (2 * Math.PI) : turn.angle;
        pose.translate(shift.x * k, shift.y * k, shift.z * k);
        if (Math.abs(angle) > 1e-5f) pose.mulPose(new Matrix4f().rotation(angle * k, turn.x, turn.y, turn.z));
    }

    // ------------------------------------------------------------------ overlays

    public static boolean hideFire() {
        if (Overlays.FIRE.i() == 0) return true;
        var p = Minecraft.getInstance().player;
        return Overlays.FIRE_RESISTANT.on() && p != null && p.hasEffect(MobEffects.FIRE_RESISTANCE);
    }

    public static float fireDrop() { return Overlays.FIRE_HEIGHT.pct() * 0.6f; }

    /** A texture drawn over the whole screen: how strong it is after the settings. */
    public static float overlay(String texture, float alpha) {
        if (texture.contains("pumpkin")) return alpha * Overlays.PUMPKIN.pct();
        if (texture.contains("powder_snow")) return alpha * Overlays.SNOW.pct();
        return alpha;
    }

    public static boolean hideVignette() { return Overlays.VIGNETTE.i() == 1 && low() <= 0; }

    /** 0..1: how much of the low health red to show. */
    private static float low() {
        var p = Minecraft.getInstance().player;
        int from = Overlays.VIGNETTE_HEALTH.i();
        if (p == null || from == 0) return 0;
        return Mth.clamp(1.2f - p.getHealth() / from, 0, 1) * (p.getHealth() < from ? 1 : 0);
    }

    /** The game darkens each channel by this colour, so black edges are white here and red ones cyan. */
    public static int vignette(int game) {
        if ((game >> 16 & 255) != (game >> 8 & 255)) return game; // the world border's own warning
        float low = low();
        if (Overlays.VIGNETTE.i() == 0 && low <= 0) return game;
        int c = Overlays.VIGNETTE_COLOR.argb();
        float s = Overlays.VIGNETTE.i() == 2 ? Overlays.VIGNETTE_STRENGTH.pct() : Overlays.VIGNETTE.i() == 1 ? 0 : (game & 255) / 255f;
        s *= (c >>> 24) / 255f;
        float r = s * (1 - (c >> 16 & 255) / 255f), g = s * (1 - (c >> 8 & 255) / 255f), b = s * (1 - (c & 255) / 255f);
        if (low > 0) {
            r *= 1 - low;
            g = Math.max(g, low * 0.8f);
            b = Math.max(b, low * 0.8f);
        }
        return 0xFF000000 | Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
    }

    // ------------------------------------------------------------------ world

    /** Grass and ferns are plants you can walk through and never need to see. */
    public static boolean hidden(BlockState s) {
        if (!World.FOLIAGE.on()) return false;
        var b = s.getBlock();
        return b instanceof net.minecraft.world.level.block.TallGrassBlock || b instanceof net.minecraft.world.level.block.DryVegetationBlock
                || s.is(net.minecraft.world.level.block.Blocks.TALL_GRASS) || s.is(net.minecraft.world.level.block.Blocks.LARGE_FERN);
    }

    private static boolean foliageWas;

    /** Chunks are built with or without the grass, so they're rebuilt when it changes. */
    static void tick(Minecraft mc) {
        if (mc.level == null) {
            foliageWas = World.FOLIAGE.on();
        } else if (foliageWas != World.FOLIAGE.on()) {
            foliageWas = World.FOLIAGE.on();
            vantage.compat.Mc.reloadChunks();
        }
    }

    public static boolean hideBobber(net.minecraft.world.entity.projectile.FishingHook hook) {
        return World.BOBBER.i() == 2 || World.BOBBER.i() == 1 && hook.getHookedIn() == Minecraft.getInstance().player && hook.getHookedIn() != null;
    }

    // ------------------------------------------------------------------ held items

    private static int kind(ItemStack s) {
        if (s.isEmpty()) return 7;
        if (s.getItem() instanceof ShieldItem) return 2;
        if (s.is(Items.TOTEM_OF_UNDYING)) return 3;
        if (s.is(Items.BOW) || s.is(Items.CROSSBOW)) return 4;
        if (s.is(ItemTags.SWORDS) || s.has(DataComponents.TOOL) || s.has(DataComponents.WEAPON)) return 1;
        if (s.has(DataComponents.CONSUMABLE) || s.has(DataComponents.POTION_CONTENTS)) return 5;
        return s.getItem() instanceof BlockItem ? 6 : 0;
    }

    private static IntOption[] pose(ItemStack s) {
        int k = kind(s);
        return Hand.POSE[Hand.OWN[k].on() ? k : 0];
    }

    /** Before the arm is placed: moves the whole item on your screen. */
    public static void moveItem(PoseStack pose, ItemStack s, boolean right) {
        if (!Hand.ENABLED.on()) return;
        IntOption[] p = pose(s);
        if (p[0].i() == 0 && p[1].i() == 0 && p[2].i() == 0) return;
        pose.translate((right ? 1 : -1) * p[0].i() / 100f, p[1].i() / 100f, -p[2].i() / 100f);
    }

    /** Where the item itself is drawn: turns and resizes it around your hand. */
    public static void turnItem(PoseStack pose, ItemStack s, boolean right) {
        if (!Hand.ENABLED.on()) return;
        IntOption[] p = pose(s);
        float rad = (float) Math.PI / 180, side = right ? 1 : -1;
        if (p[4].i() != 0 || p[5].i() != 0 || p[6].i() != 0) {
            pose.last().pose().rotate(new Quaternionf().rotationXYZ(p[4].i() * rad, side * p[5].i() * rad, side * p[6].i() * rad));
            pose.last().normal().rotate(new Quaternionf().rotationXYZ(p[4].i() * rad, side * p[5].i() * rad, side * p[6].i() * rad));
        }
        float k = p[3].pct();
        if (k != 1) pose.scale(k, k, k);
    }

    /** How long your own swing looks, in ticks. */
    public static int swing(Object entity, int ticks) {
        if (!Hand.ENABLED.on() || Hand.SWING.i() == 100 || entity != Minecraft.getInstance().player) return ticks;
        return Math.max(1, Math.round(ticks * Hand.SWING.pct()));
    }
}
