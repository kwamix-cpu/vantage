package vantage;

import net.minecraft.client.KeyMapping;

import java.util.ArrayList;
import java.util.List;

/** Every keybind Vantage has, in the order the Keybinds menu lists them (1.3.14). */
public final class Binds {
    private Binds() {}

    public record Bind(KeyMapping key, String name, String description) {}

    private static final List<Bind> ALL = new ArrayList<>();

    /** Registers a keybind with the game (in Vantage's Controls category) and lists it in the Keybinds menu. */
    public static KeyMapping add(String name, String description, int glfwKey) {
        KeyMapping k = vantage.compat.Hooks.key(name, glfwKey);
        ALL.add(new Bind(k, name, description));
        return k;
    }

    public static List<Bind> all() { return ALL; }

    /** The other keybinds (Vantage's or the game's) on the same key, by name, or an empty list. */
    public static List<String> clashes(KeyMapping k) {
        List<String> out = new ArrayList<>();
        if (k == null || k.isUnbound()) return out;
        try {
            for (KeyMapping o : net.minecraft.client.Minecraft.getInstance().options.keyMappings) {
                if (o == k || o.isUnbound() || !o.same(k)) continue;
                String n = null;
                for (Bind b : ALL) if (b.key() == o) n = b.name();
                out.add(n != null ? n : net.minecraft.network.chat.Component.translatable(o.getName()).getString());
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
