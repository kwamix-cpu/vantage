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

    // ------------------------------------------------------------------ single settings (1.3.14-beta.11)

    /** One of Animatium's switches, shown on Vantage's own page: which of its groups it's in, its name there, and ours. */
    public record Toggle(String group, String field, String label, String description) {}

    public static final Toggle[] HITS = {
            new Toggle("items", "itemUsageSwinging", "Swing while using an item", "Block-hitting: your arm swings while you eat, block or draw a bow"),
            new Toggle("movement", "legacyDamageTilt", "Old damage tilt", "The view tilts the same way every time, whoever hit you"),
            new Toggle("other", "damageTintArmor", "Armour turns red too", "The red flash covers armour, not only skin"),
            new Toggle("screen", "disableHeartFlash", "Hearts don't flash", "Your hearts don't blink white when you're hit")};
    public static final Toggle[] ITEMS = {
            new Toggle("items", "itemPositions", "Old item positions", "Swords, rods and bows sit in your hand like before"),
            new Toggle("items", "itemPositionsInThirdPerson", "In third person too", "Old positions for the items other players hold"),
            new Toggle("items", "itemDrops2D", "Flat dropped items", "Items on the ground are flat pictures"),
            new Toggle("items", "legacyGlintSpeed", "Old enchantment glint", "The speed the enchantment shine moved at")};
    public static final Toggle[] MOVES = {
            new Toggle("movement", "longUnsneak", "Slow stand up", "Standing up from a sneak takes longer than sneaking"),
            new Toggle("movement", "rotateBackwardsWalking", "Old walking backwards", "Bodies turn when someone walks backwards"),
            new Toggle("movement", "handViewBobbingMovement", "Old hand bobbing", "Your hand moves with your steps like before"),
            new Toggle("movement", "oldCapeMovement", "Old cape movement", "Capes swing the way they did"),
            new Toggle("screen", "crosshairInThirdPerson", "Crosshair in third person", "Keep the crosshair with F5")};

    /** The switch's value, or null when this Animatium doesn't have it. */
    public static Boolean get(Toggle t) {
        try {
            Object group = group(t);
            return group.getClass().getField(t.field()).getBoolean(group);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    public static void flip(Toggle t) {
        try {
            Object group = group(t);
            var f = group.getClass().getField(t.field());
            f.setBoolean(group, !f.getBoolean(group));
            find("config.AnimatiumConfig", "save").invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            vantage.Vantage.LOG.warn("Couldn't change " + t.field() + " in Animatium", e);
        }
    }

    private static Object group(Toggle t) throws ReflectiveOperationException {
        Object config = find("config.AnimatiumConfig", "instance").invoke(null);
        return config.getClass().getField(t.group()).get(config);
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

    private static final java.util.Map<String, Method> FOUND = new java.util.concurrent.ConcurrentHashMap<>();

    private static Method find(String type, String name) throws ReflectiveOperationException {
        Method known = FOUND.get(type + "." + name);
        if (known != null) return known;
        for (Method m : Class.forName(ROOT + type).getMethods()) {
            if (m.getName().equals(name) && java.lang.reflect.Modifier.isStatic(m.getModifiers())) { FOUND.put(type + "." + name, m); return m; }
        }
        throw new NoSuchMethodException(type + "." + name);
    }
}
