package vantage.tweaks;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.ui.Fmt;
import vantage.ui.Theme;

import static vantage.config.Extras.Zoom.*;

/**
 * Zoom: a key that narrows the field of view, with the mouse slowed down to match. The idea comes from Zoomify; written for
 * Vantage. The zoom moves on a scale where every step looks as big as the last one, so 2x to 4x takes as long as 4x to 8x.
 */
public final class Zoom {
    private static final float MIN = 1.1f, MAX = 30f, NOTCH = 1.15f;

    private Zoom() {}

    private static KeyMapping key;
    private static boolean pressed;

    /** What the wheel does to the amount you picked. */
    private static float wheel = 1;
    private static long wheelAt;

    /** The movement running now: from where to where, when it started and how long it takes. */
    private static float from = 1, to = 1;
    private static long startedAt, lasts;

    /** The field of view the world was last drawn with, for what's drawn over it (waypoints). */
    private static float worldFov = 70;

    static void init() { key = vantage.Binds.add("Zoom", "Look closer. Scroll while you zoom to go closer still", 67); } // C

    /** Whether you're zooming right now (it may still be on its way in). */
    public static boolean active() {
        if (key == null || !ENABLED.on()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || Mc.screen() != null || vantage.session.SessionPlayer.active() != null) return false;
        return MODE.i() == HOLD ? key.isDown() : pressed;
    }

    static void tick(Minecraft mc) {
        while (key.consumeClick()) if (MODE.i() != HOLD) pressed = !pressed;
        if (mc.level == null || !ENABLED.on() || MODE.i() == HOLD) pressed = false;
        if (!active() && !REMEMBER.on()) wheel = 1;
    }

    private static float amount() { return Math.max(MIN, Math.min(MAX, AMOUNT.i() / 10f * wheel)); }

    /** How far it's zoomed in this moment: 1 is not at all. */
    public static float now() {
        float want = active() ? amount() : 1;
        long t = System.nanoTime();
        if (want != to) {
            from = at(t);
            // a turn of the wheel while already zoomed is a small step: don't take the whole time over it
            boolean step = to > 1 && want > 1;
            lasts = STYLE.i() == INSTANT ? 0 : (want < to && !step ? TIME_OUT.i() : step ? Math.min(120, TIME_IN.i()) : TIME_IN.i()) * 1_000_000L;
            to = want;
            startedAt = t;
        }
        return at(t);
    }

    private static float at(long t) {
        if (t - startedAt >= lasts) return to;
        return between(from, to, ease((t - startedAt) / (float) lasts, STYLE.i()));
    }

    /** Partway from one zoom to another, by ratio. */
    static float between(float a, float b, float share) { return (float) (a * Math.pow(b / a, share)); }

    static float ease(float p, int style) {
        return switch (style) {
            case SMOOTH -> p * p * (3 - 2 * p);
            case 1 -> 1 - (1 - p) * (1 - p) * (1 - p);
            default -> p;
        };
    }

    /** The field of view (degrees) that makes everything look {@code zoom} times as big. */
    static float narrowed(float fov, float zoom) {
        return (float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(fov) / 2) / zoom));
    }

    /** The world's field of view with the zoom. */
    public static float fov(float game) {
        float z = now();
        return worldFov = z == 1 ? game : narrowed(game, z);
    }

    public static float worldFov() { return worldFov; }

    /** How much of your mouse's movement still turns you. */
    public static double mouse() {
        float z = now();
        return z == 1 ? 1 : Math.pow(z, -SENSITIVITY.pct());
    }

    public static boolean cinematic() { return CINEMATIC.on() && active(); }

    /** The wheel turned: true when the zoom took it. */
    public static boolean scrolled(double notches) {
        if (notches == 0 || !SCROLL.on() || !active()) return false;
        float before = amount(), after = Math.max(MIN, Math.min(MAX, (float) (before * Math.pow(NOTCH, notches))));
        wheel = after / (AMOUNT.i() / 10f);
        wheelAt = System.currentTimeMillis();
        return true;
    }

    /** A view shake's strength with the zoom: it would look as much bigger as everything else does. */
    static float steady(float strength) { return STEADY.on() ? strength / now() : strength; }

    public static boolean hidesHand() { return HIDE_HAND.on() && active(); }

    public static boolean hidesHud() { return HIDE_HUD.on() && active(); }

    private static final Fmt FMT = new Fmt();

    /** The zoom over the crosshair, for a moment after the wheel turns. */
    public static void draw(Gfx g) {
        long age = System.currentTimeMillis() - wheelAt;
        if (!LEVEL.on() || age > 1200 || !active()) return;
        Minecraft mc = Minecraft.getInstance();
        float a = age < 800 ? 1 : 1 - (age - 800) / 400f;
        if (a < 0.05f) return;
        String s = FMT.of("%.1fx", amount());
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        g.text(mc.font, s, (w - Theme.width(mc.font, s)) / 2, h / 2 - 22, Theme.fade(0xFFFFFFFF, a), true);
    }
}
