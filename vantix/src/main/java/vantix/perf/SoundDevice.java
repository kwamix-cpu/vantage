package vantix.perf;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Changing resource packs closes the speakers and opens them again, which can take a second. Nothing about them changed, so they stay open. */
public final class SoundDevice {
    /** Sound Physics sets the speakers up itself every time they open. */
    private static final boolean ALLOWED = !FabricLoader.getInstance().isModLoaded("sound_physics_remastered");

    /** What was chosen when they were opened. */
    private static String opened;
    private static boolean loading, changing;

    private SoundDevice() {}

    private static String chosen() {
        var options = Minecraft.getInstance().options;
        return options.directionalAudio().get() + " " + options.soundDevice().get();
    }

    public static void loading(boolean on) { loading = on; }

    /** The speakers were unplugged, or others became the main ones. */
    public static void changing(boolean on) { changing = on; }

    public static boolean stays() { return ALLOWED && loading && !changing && opened != null && opened.equals(chosen()); }

    public static void opened(boolean open) { opened = open ? chosen() : null; }
}
