package vantage.perf;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Vantix, the FPS engine inside Vantage's jar (third_party/vantix). The engine is its own mod, made from
 * Polydium, so its settings are read by name.
 */
public final class Vantix {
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
                vantage.Vantage.LOG.warn("Couldn't change Vantix's {}", field.getName(), e);
            }
        }
    }

    /** Settings that only do something with another mod, and that mod. */
    private static final Map<String, String> NEEDS = Map.of("xaeroMinimapHudCache", "xaerominimap", "xaeroRadarIconCache", "xaerominimap",
            "xaeroWorldMapRegionThrottle", "xaeroworldmap", "dynamicLightOptimisticRead", "lambdynlights", "captureFriendlyBorderless", "cwb");

    private static List<Switch> switches;

    private Vantix() {}

    /** The engine's version, or null when it isn't the one running (a player's own newer Polydium takes its place). */
    public static String version() {
        return FabricLoader.getInstance().getModContainer("vantix").map(m -> m.getMetadata().getVersion().getFriendlyString().split("[+]")[0]).orElse(null);
    }

    public static List<Switch> switches() {
        if (switches != null) return switches;
        List<Switch> out = new ArrayList<>();
        if (version() != null) {
            try {
                for (Field f : Class.forName(CLIENT + "PolydiumToggles").getFields()) {
                    String needs = NEEDS.get(f.getName());
                    if (f.getType() != boolean.class || needs != null && !FabricLoader.getInstance().isModLoaded(needs)) continue;
                    // a setting without a title does nothing on this Minecraft version
                    for (var a : f.getAnnotations())
                        if (a.annotationType().getName().equals(CLIENT + "Switch")) out.add(new Switch((String) a.annotationType().getMethod("title").invoke(a), f));
                }
            } catch (ReflectiveOperationException | LinkageError e) {
                vantage.Vantage.LOG.warn("Couldn't read Vantix's settings", e);
            }
        }
        return switches = List.copyOf(out);
    }
}
