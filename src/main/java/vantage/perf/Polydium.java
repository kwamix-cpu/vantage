package vantage.perf;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;

/**
 * The Polydium that some of Vantage's 26.2 jars carry (third_party/polydium). It has no settings screen of its own, so
 * Vantage's menu shows its switches. A player's own Polydium keeps its OneConfig page instead.
 */
public final class Polydium {
    private static final String CLIENT = "org.polyfrost.polydium.client.";
    private static Boolean ours;

    private Polydium() {}

    /** A switch in Vantage's menu, and the field of PolydiumToggles behind it. */
    public record Switch(String name, String field) {}

    public static final Switch[] SWITCHES = {
            new Switch("Skip hidden terrain", "occlusionCulling"),
            new Switch("Draw sky last", "deferredSky"),
            new Switch("Keep drawn items", "guiItemBake"),
            new Switch("Keep enchanted items", "guiItemGlint"),
            new Switch("Skip hidden particles", "particleSectionCull"),
            new Switch("Background vertex copy", "backgroundVertexCopy"),
            new Switch("Early next frame", "earlyAcquire"),
            new Switch("Capture-friendly borderless", "captureFriendlyBorderless")};

    /** True when Vantage's own copy is the one running. */
    public static boolean ours() {
        if (ours == null) {
            boolean found = false;
            if (FabricLoader.getInstance().isModLoaded("polydium")) {
                try {
                    found = Class.forName(CLIENT + "PolydiumConfig").getSuperclass() == Object.class;
                } catch (ReflectiveOperationException | LinkageError e) {
                    vantage.Vantage.LOG.warn("Couldn't read Polydium's settings", e);
                }
            }
            ours = found;
        }
        return ours;
    }

    public static boolean on(Switch s) {
        try {
            return field(s).getBoolean(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    public static void flip(Switch s) {
        try {
            Field f = field(s);
            f.setBoolean(null, !f.getBoolean(null));
            Class<?> config = Class.forName(CLIENT + "PolydiumConfig");
            config.getMethod("save").invoke(config.getField("INSTANCE").get(null));
        } catch (ReflectiveOperationException | LinkageError e) {
            vantage.Vantage.LOG.warn("Couldn't change Polydium's {}", s.field(), e);
        }
    }

    private static Field field(Switch s) throws ReflectiveOperationException {
        return Class.forName(CLIENT + "PolydiumToggles").getField(s.field());
    }
}
