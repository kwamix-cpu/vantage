package vantage.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import vantage.Vantage;
import vantage.config.Settings;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Vanadium, KwamiX's FPS mod, which Overglow's jar carries as its own mod (2.0.2-beta.12). Reached by name, so Overglow
 * still runs when Fabric leaves it out (next to Ephemera) or a player's own newer Vanadium is used instead.
 */
public final class Vanadium {
    private Vanadium() {}

    public static boolean there() { return FabricLoader.getInstance().isModLoaded("vanadium"); }

    /** Its settings, which are also Minecraft's video settings, or null when they can't be opened. */
    public static Screen settings(Screen back) {
        try {
            return (Screen) Class.forName("com.vanadium.ui.VanadiumSettingsScreen").getConstructor(Screen.class).newInstance(back);
        } catch (Throwable t) {
            Vantage.LOG.warn("Could not open Vanadium's settings", t);
            return null;
        }
    }

    /**
     * Vanadium brings its own Vulkan renderer to 1.21.11, which hasn't been tried on a real graphics card yet. Until it has,
     * the copy in Overglow starts on OpenGL: switched off once, before the window opens, and a player's own choice after that stays.
     */
    public static void firstStart() {
        if (!Mc.minecraftVersion().startsWith("1.21")) return;
        var mod = FabricLoader.getInstance().getModContainer("vanadium").orElse(null);
        if (mod == null || !Bundled.inside(mod)) return;
        Path done = Settings.dir().resolve("vanadium-vulkan.txt");
        if (Files.exists(done)) return;
        try {
            Class<?> common = Class.forName("com.vanadium.VanadiumCommon");
            Object config = common.getMethod("config").invoke(null);
            config.getClass().getField("vulkanRenderer").setBoolean(config, false);
            common.getMethod("saveConfig").invoke(null);
            Files.createDirectories(Settings.dir());
            Files.writeString(done, "Vanadium's Vulkan renderer was switched off once. Switch it on under Options > Video Settings > Screen.\n");
        } catch (Throwable t) {
            Vantage.LOG.warn("Could not switch Vanadium's Vulkan renderer off", t);
        }
    }
}
