package vantage.tweaks;

import net.minecraft.client.KeyMapping;
import vantage.combat.FightTracker;
import vantage.config.Extras.Blur;

/**
 * Motion blur: every frame keeps part of the ones before it. The idea comes from Natural Motion Blur; the shader and the
 * timing are Vantage's. What's kept depends on how long the frame took, so the trail is as long at 60 frames as at 400.
 */
public final class MotionBlur {
    private MotionBlur() {}

    private static KeyMapping key;
    private static long last;

    static void init() { key = vantage.Binds.add("Toggle motion blur", "Turns motion blur on or off", -1); }

    static void tick() { while (key.consumeClick()) Blur.ENABLED.toggle(); }

    /** The share of the last picture to keep in this frame, or -1 when there's no blur. The first frame after a break keeps nothing. */
    public static float keep() {
        if (!Blur.ENABLED.on() || vantage.compat.Mc.screen() != null || Blur.FIGHTS.on() && FightTracker.active() || Blur.ZOOM.on() && Zoom.active()) {
            last = 0;
            return -1;
        }
        long now = System.nanoTime(), took = now - last;
        boolean first = last == 0 || took > 250_000_000L;
        last = now;
        return first ? 0 : keep(took / 1e6f, Blur.STRENGTH.i());
    }

    /** At full strength a picture has faded to a third after 60 ms. */
    static float keep(float tookMs, int strength) { return (float) Math.exp(-tookMs / (strength * 0.6f)); }
}
