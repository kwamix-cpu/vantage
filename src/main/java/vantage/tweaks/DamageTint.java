package vantage.tweaks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import vantage.combat.HitQuality;
import vantage.config.ColorOption;
import vantage.config.Prefs;
import vantage.hud.HudEvents;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Recolours the hurt flash. The game tints hurt entities with the top half of a small "overlay" texture, all of it the same
 * red; this paints a colour for each cause across it and eight steps of fading down it, and points every hurt entity at its
 * own spot. The game's red goes back when the setting is off. Idea from Polyfrost's DamageTint; written for Vantage.
 */
public final class DamageTint {
    private DamageTint() {}

    private static final int HIT = 0, CRIT = 1, ARROW = 2, BLAST = 3, OTHER = 4, CAUSES = 5;
    private static final int STEPS = 8;
    /** The row the game itself uses, so anything that isn't pointed elsewhere gets the full flash. */
    private static final int GAME_ROW = 3;

    /** The game's own colour. The alpha is how much of the skin is left: 70%, so the red is 30%. */
    static final int VANILLA = 0xB2FF0000;

    /** The colour of each cause now in the texture, or null for the game's own. */
    private static int[] applied;
    private static boolean failed;

    // ------------------------------------------------------------------ what hurt them

    private record Hurt(int cause, boolean mine, long at) {}

    private static final Map<LivingEntity, Hurt> HURT = new WeakHashMap<>();

    /** The server says this entity was hurt. Game thread. */
    public static void hurt(LivingEntity e, DamageSource by) {
        if (by == null) return;
        int cause = by.is(DamageTypeTags.IS_EXPLOSION) ? BLAST : by.is(DamageTypeTags.IS_PROJECTILE) ? ARROW : by.getDirectEntity() instanceof LivingEntity ? HIT : OTHER;
        HURT.put(e, new Hurt(cause, by.getEntity() == Minecraft.getInstance().player, System.currentTimeMillis()));
    }

    /** Where in the texture this entity's flash is: which cause and how far it has faded. Asked for each hurt entity while the game collects what to draw. */
    public static int spot(LivingEntity e, float partial) {
        int cause = HIT, step = 0;
        if (Prefs.Tweaks.TINT_CAUSES.on()) {
            Hurt h = HURT.get(e);
            if (h != null) {
                cause = h.cause;
                // Vantage works out your hit's quality right around when the server confirms it, so look at it here
                HitQuality q = HudEvents.lastTier;
                if (cause == HIT && h.mine && q != null && q.crit() && Math.abs(HudEvents.lastHitAt - h.at) < 400) cause = CRIT;
            }
        }
        if (Prefs.Tweaks.TINT_FADE.on() && e.hurtTime > 0 && e.deathTime == 0)
            step = step((e.hurtTime - partial) / Math.max(1, e.hurtDuration));
        return OverlayTexture.pack(cause, row(step));
    }

    /** The fading step for this much of the flash left (1 to 0). It stays strong at first. */
    static int step(float left) {
        float gone = 1 - Math.max(0, Math.min(1, left));
        return Math.min(STEPS - 1, Math.round(gone * gone * (STEPS - 1)));
    }

    static int row(int step) { return (GAME_ROW + step) % STEPS; }

    /** Whether hurt entities need their own spot. */
    public static boolean moves() { return Prefs.Tweaks.TINT.on() && (Prefs.Tweaks.TINT_FADE.on() || Prefs.Tweaks.TINT_CAUSES.on()); }

    // ------------------------------------------------------------------ the texture

    private static int[] wanted() {
        if (!Prefs.Tweaks.TINT.on()) return null;
        int[] c = new int[CAUSES];
        int main = Prefs.Tweaks.TINT_COLOR.argb();
        if (Prefs.Tweaks.TINT_RAINBOW.on()) {
            // a step every tick at most; the hue goes round once in 20 s at speed 1, once a second at 20
            float hue = (System.currentTimeMillis() % 20000L) / 20000f * Prefs.Tweaks.TINT_RAINBOW_SPEED.i() % 1f;
            main = main & 0xFF000000 | java.awt.Color.HSBtoRGB(hue, 1f, 1f) & 0xFFFFFF;
        }
        Arrays.fill(c, main);
        if (Prefs.Tweaks.TINT_CAUSES.on()) {
            ColorOption[] own = {null, Prefs.Tweaks.TINT_CRIT, Prefs.Tweaks.TINT_ARROW, Prefs.Tweaks.TINT_BLAST, Prefs.Tweaks.TINT_OTHER};
            for (int i = 1; i < CAUSES; i++) c[i] = own[i].argb();
        }
        for (int i = 0; i < CAUSES; i++) c[i] = left(Prefs.Tweaks.TINT_STRENGTH.pct() * (c[i] >>> 24) / 255f) << 24 | c[i] & 0xFFFFFF;
        return c;
    }

    /** The texture's alpha for a flash this strong (0..1): how much of the skin still shows. */
    static int left(float strength) { return Math.round((1 - strength) * 255); }

    /** Repaints when the colours changed. Render thread only (called from the client tick). */
    static void update() {
        if (failed) return;
        int[] want = wanted();
        if (Arrays.equals(want, applied)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer == null) return;
        try {
            var tex = ((vantage.mixin.OverlayTextureAccessor) mc.gameRenderer.overlayTexture()).vantage$texture();
            var img = tex.getPixels();
            if (img == null) return;
            for (int step = 0; step < STEPS; step++) {
                for (int x = 0; x < 16; x++) {
                    int color = VANILLA;
                    if (want != null) {
                        color = want[x < CAUSES ? x : HIT];
                        float strength = 1 - (color >>> 24) / 255f;
                        color = left(strength * (1 - step / (float) STEPS)) << 24 | color & 0xFFFFFF;
                    }
                    img.setPixel(x, row(step), color);
                }
            }
            tex.upload();
            applied = want;
        } catch (Throwable t) {
            failed = true; // don't retry every tick
            vantage.Vantage.LOG.warn("Couldn't change the damage tint", t);
        }
    }
}
