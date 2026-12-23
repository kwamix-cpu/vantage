package vantix.vulkan;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shaders for OpenGL have loose numbers that can be set one by one. Vulkan only takes them together, so here they go
 * into two blocks: one that stays the same while a part of the world is drawn, and one that's new for each region.
 */
final class Blocks {
    static final String WHOLE = "VantixWhole", REGION = "VantixRegion";
    private static final Pattern LOOSE = Pattern.compile("^[ \\t]*uniform[ \\t]+(?:(?:lowp|mediump|highp)[ \\t]+)?(\\w+)[ \\t]+(\\w+)[ \\t]*(?:\\[[ \\t]*(\\d+)[ \\t]*])?[ \\t]*;", Pattern.MULTILINE);
    private static final Pattern VERSION = Pattern.compile("^[ \\t]*#[ \\t]*version\\b.*$", Pattern.MULTILINE);

    /** One of the numbers. Those of pictures have no kind. */
    static final class One {
        final String name, kind;
        final int many;
        final boolean each;
        int at;

        private One(String name, String kind, int many, boolean each) {
            this.name = name;
            this.kind = kind;
            this.many = many;
            this.each = each;
        }
    }

    final Map<String, One> all = new LinkedHashMap<>();
    /** The pictures the shaders read. */
    final List<String> pictures = new ArrayList<>();
    final int whole, region;
    private final String head;

    /** The names are of those that are new more often than the others. */
    Blocks(List<String> each, String... shaders) {
        for (String s : shaders) for (Matcher m = LOOSE.matcher(s); m.find(); ) {
            if (picture(m.group(1))) {
                if (!pictures.contains(m.group(2))) pictures.add(m.group(2));
            } else all.putIfAbsent(m.group(2), new One(m.group(2), m.group(1), m.group(3) == null ? 0 : Integer.parseInt(m.group(3)), each.contains(m.group(2))));
        }
        StringBuilder out = new StringBuilder();
        whole = block(out, WHOLE, false);
        region = block(out, REGION, true);
        head = out.toString();
    }

    private static boolean picture(String kind) { return kind.contains("sampler") || kind.contains("image"); }

    private int block(StringBuilder out, String name, boolean each) {
        int at = 0;
        StringBuilder in = new StringBuilder();
        for (One o : all.values()) if (o.each == each) {
            int step = o.many > 0 ? 16 : starts(o.kind);
            o.at = at = at + step - 1 & -step;
            at += o.many > 0 ? o.many * (size(o.kind) + 15 & ~15) : size(o.kind);
            in.append("    ").append(o.kind).append(' ').append(o.name).append(o.many > 0 ? "[" + o.many + "]" : "").append(";\n");
        }
        if (at > 0) out.append("layout(std140) uniform ").append(name).append(" {\n").append(in).append("};\n");
        return at + 15 & ~15;
    }

    private static int starts(String kind) {
        return switch (kind) {
            case "float", "int", "uint", "bool" -> 4;
            case "vec2", "ivec2", "uvec2", "bvec2" -> 8;
            default -> 16;
        };
    }

    private static int size(String kind) {
        return switch (kind) {
            case "float", "int", "uint", "bool" -> 4;
            case "vec2", "ivec2", "uvec2", "bvec2" -> 8;
            case "vec3", "ivec3", "uvec3", "bvec3" -> 12;
            case "vec4", "ivec4", "uvec4", "bvec4" -> 16;
            case "mat2" -> 32;
            case "mat3" -> 48;
            case "mat4" -> 64;
            default -> throw new IllegalArgumentException("A shader has a " + kind + " that's set on its own");
        };
    }

    /** The shader with the blocks instead. */
    String fit(String shader) {
        StringBuilder out = new StringBuilder(shader.length() + head.length());
        Matcher m = LOOSE.matcher(shader);
        while (m.find()) if (!picture(m.group(1))) m.appendReplacement(out, "");
        m.appendTail(out);
        Matcher version = VERSION.matcher(out);
        int at = version.find() ? version.end() : 0;
        return out.insert(at, "\n" + head).toString();
    }
}
