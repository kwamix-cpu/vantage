package vantix.draw;

/**
 * With sharp textures on, the game looks up each dot of the ground nine times and then mixes the results, also up close
 * where it uses only the last one. There the other eight are left out.
 */
public final class Sharp {
    private Sharp() {}

    private static final String MIX = "float blendFactor = smoothstep(transitionStart, transitionEnd, maxTexelSize);";
    private static final String NEAR = "sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize)";

    public static String quick(String shader) {
        int at = shader.indexOf(MIX);
        if (at < 0 || shader.indexOf(NEAR, at) < 0 || shader.lastIndexOf("vec2 texelScreenSize", at) < 0) return shader;
        return shader.substring(0, at + MIX.length()) + " if (blendFactor == 0.0) return " + NEAR + ";" + shader.substring(at + MIX.length());
    }
}
