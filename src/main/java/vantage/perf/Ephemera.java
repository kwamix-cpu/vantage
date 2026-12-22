package vantage.perf;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

/** Ephemera, the separate performance mod in Vantage's jar (third_party/ephemera). Found by name, because 1.21.11 has none. */
public final class Ephemera {
    private Ephemera() {}

    /** Next to Polydium most of what its settings change is off, so there is nothing to open. */
    public static boolean hasSettings() {
        return FabricLoader.getInstance().isModLoaded("ephemera") && !FabricLoader.getInstance().isModLoaded("polydium");
    }

    /** Ephemera's settings over {@code parent}, or null when they can't open. */
    public static Screen settings(Screen parent) {
        try {
            return (Screen) Class.forName("com.ephemera.ui.EphemeraSettingsScreen").getConstructor(Screen.class).newInstance(parent);
        } catch (ReflectiveOperationException | LinkageError e) {
            vantage.Vantage.LOG.warn("Couldn't open Ephemera's settings", e);
            return null;
        }
    }
}
