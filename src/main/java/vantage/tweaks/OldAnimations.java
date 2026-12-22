package vantage.tweaks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;

/**
 * Animatium, the separate mod in Vantage's jar for 1.7 and 1.8 visuals (third_party/animatium). Vantage only opens its
 * settings, switches it on or off and picks one of its presets, by name, so a player's own copy of it works too.
 */
public final class OldAnimations {
    public static final String[] PRESETS = {"1.7", "1.8", "Modern"};
    private static final String[] PRESET_IDS = {"V1_7", "V1_8", "VANILLA"};
    private static final String ROOT = "org.visuals.legacy.animatium.";

    private OldAnimations() {}

    public static boolean on() {
        return call("Animatium", "isEnabled") instanceof Boolean b && b;
    }

    public static void set(boolean on) {
        try {
            find("Animatium", "setEnabled").invoke(null, on);
            if (Minecraft.getInstance().level != null) call("Animatium", "reload");
        } catch (ReflectiveOperationException | LinkageError e) {
            vantage.Vantage.LOG.warn("Couldn't switch Animatium", e);
        }
    }

    /** Animatium's settings over {@code parent}, or null when it isn't there. */
    public static Screen settings(Screen parent) {
        try {
            return (Screen) find("config.AnimatiumConfig", "getConfigScreen").invoke(null, parent);
        } catch (ReflectiveOperationException | LinkageError e) {
            vantage.Vantage.LOG.warn("Couldn't open Animatium's settings", e);
            return null;
        }
    }

    /** The preset last picked, as an index into {@link #PRESETS}. */
    public static int preset() {
        try {
            Object now = find("util.config.GeneralConfigUtil", "getEnum").invoke(null, "preset_version", presetOf(2));
            for (int i = 0; i < 3; i++) if (PRESET_IDS[i].equals(((Enum<?>) now).name())) return i;
        } catch (ReflectiveOperationException | LinkageError e) {
            vantage.Vantage.LOG.debug("No Animatium preset", e);
        }
        return 2;
    }

    /** Sets everything to how that version looked. Changes the player's own Animatium settings. */
    public static boolean usePreset(int index) {
        try {
            Object preset = presetOf(index);
            preset.getClass().getMethod("apply", boolean.class).invoke(preset, Minecraft.getInstance().level != null);
            Class.forName(ROOT + "util.config.GeneralConfigUtil").getMethod("put", String.class, String.class)
                    .invoke(null, "preset_version", PRESET_IDS[index]);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            vantage.Vantage.LOG.warn("Couldn't use the Animatium preset", e);
            return false;
        }
    }

    private static Object presetOf(int index) throws ReflectiveOperationException {
        return Class.forName(ROOT + "util.config.PresetVersion").getField(PRESET_IDS[index]).get(null);
    }

    private static Object call(String type, String method) {
        try {
            return find(type, method).invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private static Method find(String type, String name) throws ReflectiveOperationException {
        for (Method m : Class.forName(ROOT + type).getMethods()) {
            if (m.getName().equals(name) && java.lang.reflect.Modifier.isStatic(m.getModifiers())) return m;
        }
        throw new NoSuchMethodException(type + "." + name);
    }
}
