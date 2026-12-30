package vantage.ui.pages;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import vantage.Binds;
import vantage.Vantage;
import vantage.compat.Hooks;
import vantage.compat.Mc;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.hud.Hud;
import vantage.ui.MenuScreen;
import vantage.ui.Page;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A key for every mod that turns it on or off (2.0.1). Mods that had such a keybind keep it and share it with Minecraft's Controls; the
 * others' keys are kept in Overglow's settings, so Controls doesn't fill up with sixty empty lines.
 */
public final class ModKeys {
    private ModKeys() {}

    /** The mod waiting for a key, if any. */
    static ModsPage.Mod listening;

    /** The keybind that already does this for the mod, or null. */
    private static KeyMapping shared(ModsPage.Mod m) {
        if (m.module == Hud.PITCH) return Vantage.aimHudKey();
        if (m.module == Hud.SPRINT) return vantage.tweaks.Tweaks.sprintKey();
        if (m.module != null) return null;
        return switch (m.name) {
            case "Crosshair" -> Vantage.crosshairKey();
            case "Light" -> vantage.tweaks.Tweaks.brightKey();
            case "Stream mode" -> vantage.tweaks.Tweaks.streamKey();
            case "Motion blur" -> vantage.tweaks.MotionBlur.key();
            case "Waypoints" -> vantage.tweaks.Waypoints.toggleKey();
            default -> null;
        };
    }

    // ------------------------------------------------------------------ our own

    private static String read;
    private static final Map<String, Integer> KEYS = new LinkedHashMap<>();

    private static Map<String, Integer> keys() {
        String now = Prefs.Appearance.MOD_KEYS.get();
        if (now.equals(read)) return KEYS;
        read = now;
        KEYS.clear();
        for (String s : now.split("\\|")) {
            int eq = s.lastIndexOf('=');
            if (eq > 0) try { KEYS.put(s.substring(0, eq), Integer.parseInt(s.substring(eq + 1))); } catch (NumberFormatException ignored) { }
        }
        return KEYS;
    }

    private static void put(String mod, int key) {
        Map<String, Integer> k = new LinkedHashMap<>(keys());
        if (key < 0) k.remove(mod); else k.put(mod, key);
        StringBuilder b = new StringBuilder();
        k.forEach((n, v) -> b.append(b.isEmpty() ? "" : "|").append(n).append('=').append(v));
        Prefs.Appearance.MOD_KEYS.set(b.toString());
        Settings.save();
    }

    static void clearOwn() {
        Prefs.Appearance.MOD_KEYS.set("");
        Settings.save();
    }

    // ------------------------------------------------------------------ any mod's

    /** The key's name as the menus show it, or null when the mod has none. */
    static String name(ModsPage.Mod m) {
        KeyMapping k = shared(m);
        if (k != null) return Vantage.keyName(k);
        Integer c = keys().get(m.name);
        return c == null ? null : Hooks.keyName(c);
    }

    static void set(ModsPage.Mod m, int key) {
        KeyMapping k = shared(m);
        if (k != null) Hooks.rebind(k, key, -1);
        else put(m.name, key);
        if (key >= 0) DOWN.add(key);   // it's held now, and shouldn't count until it's let go
    }

    /** What else this mod's key does, by name. */
    static List<String> also(ModsPage.Mod m) {
        KeyMapping k = shared(m);
        if (k != null) return Binds.clashes(k);
        Integer c = keys().get(m.name);
        List<String> out = new ArrayList<>();
        if (c == null) return out;
        for (KeyMapping o : Minecraft.getInstance().options.keyMappings) {
            if (o.isUnbound() || o.getCategory() == KeyMapping.Category.DEBUG || Hooks.keyCode(o) != c) continue;
            out.add(Binds.name(o));
        }
        for (var e : keys().entrySet()) if (!e.getKey().equals(m.name) && e.getValue().equals(c)) out.add(e.getKey());
        return out;
    }

    /** The mods that this keyboard key (a GLFW code) turns on and off, beside the game's own keybinds. */
    public static List<String> on(int key) {
        List<String> out = new ArrayList<>();
        if (key >= 0) keys().forEach((n, c) -> { if (c == key) out.add("Turn " + n + " on or off"); });
        return out;
    }

    /** The mods with a key of their own, for the Keybinds page. */
    static List<ModsPage.Mod> withKeys() {
        List<ModsPage.Mod> out = new ArrayList<>();
        for (ModsPage.Mod m : ModsPage.mods()) if (shared(m) == null && keys().containsKey(m.name) && ModsPage.listed(m)) out.add(m);
        return out;
    }

    // ------------------------------------------------------------------ in the game

    private static final Set<Integer> DOWN = new HashSet<>();

    /** Every tick: a key that goes down in the game (not in a menu or the chat) turns its mods on or off. */
    public static void tick() {
        if (keys().isEmpty()) return;
        boolean playing = Mc.screen() == null && Minecraft.getInstance().level != null;
        for (int key : new HashSet<>(keys().values())) {
            if (!Mc.keyDown(key)) { DOWN.remove(key); continue; }
            if (!DOWN.add(key) || !playing) continue;
            for (ModsPage.Mod m : ModsPage.mods()) if (Integer.valueOf(key).equals(keys().get(m.name)) && ModsPage.listed(m)) m.flip();
        }
    }

    // ------------------------------------------------------------------ the button on a mod's page

    /** The mod whose settings this page shows, or null. */
    public static ModsPage.Mod of(Page p) {
        if (p instanceof ModulePage mp) {
            for (ModsPage.Mod m : ModsPage.mods()) if (m.module == mp.module()) return m;
            return null;
        }
        if (p == Pages.WAYPOINTS || p == Pages.CROSSHAIR || p instanceof OldAnimationsPage || p instanceof NametagsPage || p instanceof OptionsPage || p instanceof ExtrasPage)
            for (ModsPage.Mod m : ModsPage.mods()) if (m.module == null && titles().get(m).equals(p.title())) return m;
        return null;
    }

    private static Map<ModsPage.Mod, String> titles;

    private static Map<ModsPage.Mod, String> titles() {
        if (titles == null) {
            titles = new java.util.IdentityHashMap<>();
            for (ModsPage.Mod m : ModsPage.mods()) if (m.module == null) titles.put(m, m.page.get().title());
        }
        return titles;
    }

    public static String button(ModsPage.Mod m) {
        if (listening == m) return "Press a key";
        String n = name(m);
        return n == null ? "None" : n;
    }

    public static boolean waiting(ModsPage.Mod m) { return listening == m; }

    public static boolean twice(ModsPage.Mod m) { return !also(m).isEmpty(); }

    public static String tip(ModsPage.Mod m) {
        if (listening == m) return "Press the key for " + m.shownName() + "\nEsc: leave it as it is";
        String n = name(m);
        List<String> also = also(m);
        return "Key to turn " + m.shownName() + " on or off\nNow: " + (n == null ? "None" : n) + (also.isEmpty() ? "" : "\nAlso used by: " + String.join(", ", also)) + "\nClick, then press any key.\nRight-click takes the key away.";
    }

    public static void click(MenuScreen s, ModsPage.Mod m, boolean away) {
        if (!away) { listening = listening == m ? null : m; return; }
        listening = null;
        if (name(m) == null) return;
        set(m, -1);
        s.toast(m.shownName() + " has no key now.");
    }

    /** A key went down while a mod waits for one. True when it was used. */
    public static boolean pressed(MenuScreen s, int key) {
        if (listening == null) return false;
        ModsPage.Mod m = listening;
        listening = null;
        if (key == 256 || key < 0) return true;
        set(m, key);
        List<String> also = also(m);
        s.toast(name(m) + " turns " + m.shownName() + " on and off now." + (also.isEmpty() ? "" : " It's also used by " + String.join(", ", also) + "."));
        return true;
    }
}
