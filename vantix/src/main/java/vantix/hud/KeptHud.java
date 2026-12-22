package vantix.hud;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import vantix.config.Prefs;

/**
 * The HUD is put together a set number of times a second instead of in every frame. In the frames between, the graphics
 * card is told to draw what it still has, so nothing about how the HUD looks changes.
 */
public final class KeptHud {
    /** What draws the menus and HUD. */
    public interface Drawer {
        /** Whether everything the last HUD was drawn with is still there. */
        boolean vantix$whole();
    }

    private KeptHud() {}

    private static boolean again, keep, kept;
    private static long made;
    private static int width, height;
    private static double scale;

    /** At the start of the HUD's part of a frame, with whether there is only the HUD to draw. Says whether to draw the last one again. */
    public static boolean start(boolean onlyHud, Drawer drawer) {
        boolean on = onlyHud && Prefs.Performance.KEEP_HUD.on();
        Window w = Minecraft.getInstance().getWindow();
        long now = System.nanoTime();
        again = on && kept && now - made < 1_000_000_000L / Prefs.Performance.HUD_RATE.get()
                && width == w.getWidth() && height == w.getHeight() && scale == w.getGuiScale() && drawer.vantix$whole();
        if (!again) {
            keep = on;
            made = now;
            width = w.getWidth();
            height = w.getHeight();
            scale = w.getGuiScale();
        }
        return again;
    }

    public static boolean again() { return again; }

    /** Whether what is drawn now should stay for the next frames. */
    public static boolean keep() { return kept = keep; }

    /** Before a new HUD is made: whether the last one was kept and has to be put away. */
    public static boolean putAway() {
        boolean was = kept;
        kept = false;
        return was;
    }
}
