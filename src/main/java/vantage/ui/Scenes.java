package vantage.ui;

/** The names of the main menu's backgrounds, and which is showing. Aurora Client's pictures (MIT, Kalib), read by {@link SceneLoader}. */
public final class Scenes {
    private Scenes() {}

    /** The last one is the picture Minecraft itself comes with. */
    public static final String[] NAMES = {"Frozen inlet", "Starlit shore", "Violet mesa", "Alpine ridge", "Cherry grove", "Coral dunes", "Polar ocean", "Rose savanna", "Minecraft's own"};

    /** The folder of this one's pictures, or null for Minecraft's own. */
    static String folder(int i) { return i < 0 || i >= NAMES.length - 1 ? null : NAMES[i].toLowerCase(java.util.Locale.ROOT).replace(' ', '_'); }

    /** You're in a world: the picture isn't needed. */
    public static void inWorld() { SceneLoader.drop(); }

    /** The picked background's texture while the custom main menu is on, else the game's. */
    public static net.minecraft.resources.Identifier texture(net.minecraft.resources.Identifier original) {
        try {
            return SceneLoader.texture(original);
        } catch (Throwable t) {
            return original;
        }
    }
}
