package vantix.hud;

import vantix.config.Prefs;

/**
 * Items in menus that move, such as enchanted ones, a clock or a compass. The game draws each of them anew in every
 * frame; here they are drawn as often as the HUD is.
 */
public final class MovingItems {
    private MovingItems() {}

    private static long last;

    /** Whether they are drawn anew now. Asked once a frame. */
    public static boolean due() {
        if (!Prefs.Performance.KEEP_HUD.on()) return true;
        long now = System.nanoTime();
        // a little early, so that a screen with the same rate never misses its turn
        if (now - last < 750_000_000L / Prefs.Performance.HUD_RATE.i()) return false;
        last = now;
        return true;
    }
}
