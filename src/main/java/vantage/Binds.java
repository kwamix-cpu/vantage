package vantage;

import net.minecraft.client.KeyMapping;

import java.util.ArrayList;
import java.util.List;

/** Every keybind Vantage has, in the order the Keybinds menu lists them (1.3.13). */
public final class Binds {
    private Binds() {}

    public record Bind(KeyMapping key, String name, String description) {
        /** Its mod is locked off for you, so the keybind has nothing to do. */
        public boolean gone() { return "Toggle Aim HUD".equals(name) && !vantage.hud.Hud.PITCH.listed(); }
    }

    private static final List<Bind> ALL = new ArrayList<>();

    /** Registers a keybind with the game (in Vantage's Controls category) and lists it in the Keybinds menu. */
    public static KeyMapping add(String name, String description, int glfwKey) {
        KeyMapping k = vantage.compat.Hooks.key(name, glfwKey);
        ALL.add(new Bind(k, name, description));
        return k;
    }

    public static List<Bind> all() { return ALL; }

    /** Is this the key (a GLFW code) the keybind is set to? */
    public static boolean is(KeyMapping k, int glfwKey) { return k != null && !k.isUnbound() && glfwKey >= 0 && vantage.compat.Hooks.keyCode(k) == glfwKey; }

    /**
     * Once the game has read its key settings: unbound keys saved by 26.3 betas as "-1" crash the game when a world
     * opens, so they become properly unbound; and "Open Vantage" moves from Insert, the old default, to Right Shift.
     */
    static void started(KeyMapping open) {
        for (Bind b : ALL) if (!b.key().isUnbound() && b.key().saveString().endsWith(".-1")) vantage.compat.Hooks.rebind(b.key(), -1, -1);
        if (vantage.config.Prefs.Appearance.OPEN_KEY_MOVED.on()) return;
        if (open.saveString().equals("key.keyboard.insert")) vantage.compat.Hooks.rebind(open, 344, -1);
        vantage.config.Prefs.Appearance.OPEN_KEY_MOVED.set(true);
    }

    /** The keys you press together with F3, which never get in the way of the same key alone. */
    private static boolean debug(KeyMapping k) { return k.getCategory() == KeyMapping.Category.DEBUG; }

    /** What a keybind is called in the menus. */
    public static String name(KeyMapping k) {
        for (Bind b : ALL) if (b.key() == k) return b.name();
        return net.minecraft.network.chat.Component.translatable(k.getName()).getString();
    }

    /** The other keybinds (Vantage's or the game's) on the same key, by name, or an empty list. */
    public static List<String> clashes(KeyMapping k) {
        List<String> out = new ArrayList<>();
        if (k == null || k.isUnbound() || debug(k)) return out;
        try {
            for (KeyMapping o : net.minecraft.client.Minecraft.getInstance().options.keyMappings) {
                if (o == k || o.isUnbound() || debug(o) || !o.same(k)) continue;
                out.add(name(o));
            }
            out.addAll(vantage.ui.pages.ModKeys.on(vantage.compat.Hooks.keyCode(k)));
        } catch (Throwable ignored) {
        }
        return out;
    }
}
