package vantix.still;

import net.fabricmc.loader.api.FabricLoader;

/** What Vantix needs to know about shaders: Iris packs, and the game's own ones with a place to put a whole buffer. */
public final class Shaders {
    private Shaders() {}

    private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");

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
