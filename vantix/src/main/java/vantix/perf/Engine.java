package vantix.perf;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * The part of Vantix that is still made from Polydium (vantix/engine). It's its own mod inside Vantix's jar, so its settings
 * are read by name.
 */
public final class Engine {
    private static final String CLIENT = "org.polyfrost.polydium.client.";

    /** An on/off setting of the engine. */
    public record Switch(String name, Field field) {
        public boolean on() {
            try {
                return field.getBoolean(null);
            } catch (IllegalAccessException e) {
                return false;
            }
        }

        public void flip() {
            try {
                field.setBoolean(null, !on());
                Class<?> config = Class.forName(CLIENT + "PolydiumConfig");
                config.getMethod("save").invoke(config.getField("INSTANCE").get(null));
            } catch (ReflectiveOperationException | LinkageError e) {
                vantix.Vantix.LOG.warn("Couldn't change Vantix's {}", field.getName(), e);
            }
        }
    }

    private static List<Switch> switches;

    private Engine() {}

    /** False when a player's own newer Polydium runs instead. */
    public static boolean there() { return FabricLoader.getInstance().isModLoaded("vantix_engine"); }

    public static List<Switch> switches() {
        if (switches != null) return switches;
        List<Switch> out = new ArrayList<>();
        if (there()) {
            try {
                for (Field f : Class.forName(CLIENT + "PolydiumToggles").getFields()) {
                    if (f.getType() != boolean.class) continue;
                    // a setting without a title does nothing on this Minecraft version
                    for (var a : f.getAnnotations())
                        if (a.annotationType().getName().equals(CLIENT + "Switch")) out.add(new Switch((String) a.annotationType().getMethod("title").invoke(a), f));
                }
            } catch (ReflectiveOperationException | LinkageError e) {
                vantix.Vantix.LOG.warn("Couldn't read Vantix's settings", e);
            }
        }
        return switches = List.copyOf(out);
    }
}
