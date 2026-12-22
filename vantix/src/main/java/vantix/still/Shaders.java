package vantix.still;

import net.fabricmc.loader.api.FabricLoader;
import vantix.Vantix;
import vantix.config.Prefs;

import java.util.function.BooleanSupplier;

/** What Vantix needs to know about shaders: Iris packs, and the game's own ones with a place to put a whole buffer. */
public final class Shaders {
    private Shaders() {}

    private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");

    /** Whether Iris is installed. */
    public static boolean there() { return IRIS; }

    /** An Iris shader pack is on. It draws entities its own way, so Vantix leaves them to it. */
    public static boolean inUse() {
        if (!IRIS) return false;
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return (boolean) api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    /** Whether Iris draws shadows now. Asked for every sign and item, so it's looked up once. */
    private static final BooleanSupplier SHADOWS = IRIS ? shadows() : () -> false;

    private static BooleanSupplier shadows() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object iris = api.getMethod("getInstance").invoke(null);
            var ask = java.lang.invoke.MethodHandles.publicLookup().unreflect(api.getMethod("isRenderingShadowPass")).bindTo(iris);
            return java.lang.invoke.MethodHandleProxies.asInterfaceInstance(BooleanSupplier.class, ask);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Vantix.LOG.warn("Can't tell when shaders draw shadows, so everything is drawn in them", e);
            return () -> false;
        }
    }

    /** A shader's shadows are being drawn, and what can't be seen in a shadow is to be left out. */
    public static boolean plainShadows() { return IRIS && Prefs.Performance.SHADER_SHADOWS.on() && SHADOWS.getAsBoolean(); }

    /** Before the path of the game's vertex shader that one of ours is made from, as in vantix:moved/core/entity. */
    public static final String MOVED = "moved/";

    /**
     * The game's own shader with ModelOffset added to every position. The game's entity shaders work out fog from the
     * position itself, so a buffer that starts at its own corner needs this. Works with packs that change the shader.
     */
    public static String moved(String source) {
        if (source == null || !source.contains("ModelOffset") && !source.contains("dynamictransforms")) return source;
        return source.replaceFirst("(?m)^(.*\\bin\\s+vec3\\s+Position\\s*;.*)$", "$1\n#define Position (Position + ModelOffset)");
    }
}
