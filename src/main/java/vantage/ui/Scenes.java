package vantage.ui;

/** The names of the main menu's backgrounds, and which is showing. Where the pictures come from is in THIRD_PARTY_NOTICES.md. Read by {@link SceneLoader}. */
public final class Scenes {
    private Scenes() {}

    /** After the places: the picture Minecraft itself comes with, and one of your own (2.0.1). */
    public static final String[] NAMES = {"Frozen inlet", "Starlit shore", "Violet mesa", "Alpine ridge", "Cherry grove", "Coral dunes", "Polar ocean", "Rose savanna", "Minecraft's own", "Your own picture"};
    /** How many are places from the jar. */
    static final int PLACES = 8, GAME = 8, OWN = 9;
    /** The colour each of them has most of, for "Colours match the place". */
    static final int[] COLORS = {0xFF4FE0A0, 0xFFB7E36A, 0xFFC07BFF, 0xFF3FD6B0, 0xFFFF9CC4, 0xFF8F9BFF, 0xFFFF6F91, 0xFFFFB08A, 0xFFD8C27A, 0xFF8F9BFF};

    /** The one behind the main menu now: the picked one, or today's. */
    static int now() {
        var a = vantage.config.Prefs.Appearance.SCENE_DAILY;
        return a.on() ? (int) Math.floorMod(java.time.LocalDate.now().toEpochDay() * 5, (long) PLACES) : vantage.config.Prefs.Appearance.SCENE.i();
    }

    /** The folder of this one's pictures, or null for Minecraft's own. */
    static String folder(int i) { return i < 0 || i >= PLACES ? null : NAMES[i].toLowerCase(java.util.Locale.ROOT).replace(' ', '_'); }

    /** You're in a world: the picture isn't needed. */
    public static void inWorld() {
        SceneLoader.drop();
        SceneArt.rest(0);
    }

    /** Every tick out of a world: a video nobody has seen for a while stops. */
    public static void tick() { SceneArt.rest(30_000); }

    /** Draws your own background over the whole screen. False when another one is picked. */
    public static boolean own(vantage.compat.Gfx g, int width, int height) {
        try {
            if (now() != OWN || !SceneArt.hasOwn() || !vantage.config.Prefs.Appearance.TITLE_MENU.on()) return false;
            g.fill(0, 0, width, height, 0xFF0A111C);
            float p = g.pixelScale();
            SceneArt.Pic pic = SceneArt.background(Math.round(width * p), Math.round(height * p));
            if (pic != null) pic.cover(g, 0, 0, width, height, SceneArt.there() << 24 | 0xFFFFFF);
            return true;
        } catch (RuntimeException | LinkageError e) {
            vantage.Vantage.LOG.debug("Your own background couldn't be drawn", e);
            return false;
        }
    }

    /** The server list has a panel of its own to read on, so the place behind it needn't be blurred. */
    public static boolean sharpBehind(net.minecraft.client.gui.screens.Screen s) {
        return s instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen && net.minecraft.client.Minecraft.getInstance().level == null
                && vantage.config.Prefs.Appearance.TITLE_MENU.on() && GameScreens.styled(s);
    }

    /** The picked background's texture while the custom main menu is on, else the game's. */
    public static net.minecraft.resources.Identifier texture(net.minecraft.resources.Identifier original) {
        try {
            return SceneLoader.texture(original);
        } catch (Throwable t) {
            return original;
        }
    }
}
