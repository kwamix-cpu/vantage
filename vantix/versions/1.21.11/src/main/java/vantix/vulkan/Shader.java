package vantix.vulkan;

import com.mojang.blaze3d.shaders.ShaderType;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;
import vantix.Vantix;
import vantix.draw.ShaderStore;
import vantix.pack.Lines;
import vantix.vk.Words;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Translates shaders written for OpenGL into what Vulkan takes. */
final class Shader {
    private Shader() {}

    /** Changed when shaders are translated in another way, so that the kept ones aren't used. */
    private static final String WAY = "1.21.11/1";
    private static final Pattern VERSION = Pattern.compile("^[ \\t]*#[ \\t]*version\\b.*$", Pattern.MULTILINE);
    private static final Pattern CORNER = Pattern.compile("\\bgl_VertexID\\b"), COPY = Pattern.compile("\\bgl_InstanceID\\b");
    /** A kind of thing in Vulkan, and any name in OpenGL. */
    private static final Pattern SAMPLER = Pattern.compile("\\bsampler\\b");
    /** Names from long ago that drivers still take. */
    private static final Pattern OLD = Pattern.compile("\\btexture(?:2D|3D|Cube)(Lod|Proj)?(?=\\s*\\()");

    /** Not every card can do these with Vulkan, and the plain ones are the same on most. */
    private static final Pattern FINE = Pattern.compile("\\bdFd([xy])(?:Fine|Coarse)(?=\\s*\\()");

    private static final class Tools {
        static final long COMPILER = Shaderc.shaderc_compiler_initialize(), OPTIONS = Shaderc.shaderc_compile_options_initialize();

        static {
            Shaderc.shaderc_compile_options_set_target_env(OPTIONS, Shaderc.shaderc_target_env_vulkan, Shaderc.shaderc_env_version_vulkan_1_1);
            Shaderc.shaderc_compile_options_set_auto_bind_uniforms(OPTIONS, true);
            Shaderc.shaderc_compile_options_set_auto_map_locations(OPTIONS, true);
            Shaderc.shaderc_compile_options_set_optimization_level(OPTIONS, Shaderc.shaderc_optimization_level_zero);
        }
    }

    /** The translated shader, or null when there's a mistake in it. */
    static @Nullable Spirv translate(String source, ShaderType type, String name, List<Missing> missing) {
        String text = Lines.join(fit(source, type, missing));
        ByteBuffer key = ShaderStore.name(WAY, type, text);
        ByteBuffer kept = ShaderStore.game().find(key);
        if (kept != null) try {
            return new Spirv(kept);
        } catch (RuntimeException e) {
            Vantix.LOG.debug("The kept translation of {} doesn't work", name, e);
        } finally {
            MemoryUtil.memFree(kept);
        }
        int kind = type == ShaderType.VERTEX ? Shaderc.shaderc_vertex_shader : Shaderc.shaderc_fragment_shader;
        ByteBuffer from = MemoryUtil.memUTF8(text, false), title = MemoryUtil.memUTF8(name), start = MemoryUtil.memUTF8("main");
        long result = 0;
        try {
            result = Words.compile(Tools.OPTIONS, o -> Shaderc.shaderc_compile_into_spv(Tools.COMPILER, from, kind, title, start, o));
            if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
                Vantix.LOG.error("Couldn't compile {} shader ({}): {}", type.getName(), name, Shaderc.shaderc_result_get_error_message(result));
                return null;
            }
            ByteBuffer code = Shaderc.shaderc_result_get_bytes(result);
            ShaderStore.game().keep(key, code);
            return new Spirv(code);
        } finally {
            if (result != 0) Shaderc.shaderc_result_release(result);
            MemoryUtil.memFree(from);
            MemoryUtil.memFree(title);
            MemoryUtil.memFree(start);
        }
    }

    /** Something the second shader reads and the first one never gives. */
    record Missing(String kind, String name) {
        static @Nullable Missing of(String name, String reader) {
            Matcher m = Pattern.compile("\\bin\\s+(?:(?:lowp|mediump|highp)\\s+)?(\\w+)\\s+" + Pattern.quote(name) + "\\s*;").matcher(reader);
            return m.find() ? new Missing(m.group(1), name) : null;
        }

        boolean whole() { return kind.startsWith("i") || kind.startsWith("u"); }
    }

    /**
     * What's different: the names for the number of a corner or copy, words that mean something else, and how far away
     * something is goes from 0 to 1 and not from -1. What the shader does itself is kept as it is, under another name
     * that's called first.
     */
    static String fit(String source, ShaderType type, List<Missing> missing) {
        source = SAMPLER.matcher(source).replaceAll("vantix_sampler");
        source = OLD.matcher(source).replaceAll("texture$1");
        source = FINE.matcher(source).replaceAll("dFd$1");
        if (type != ShaderType.VERTEX) return source;
        source = CORNER.matcher(source).replaceAll("gl_VertexIndex");
        // the game always starts at the first copy, where both are the same
        source = COPY.matcher(source).replaceAll("gl_InstanceIndex");
        Matcher version = VERSION.matcher(source);
        int at = version.find() ? version.end() : 0;
        StringBuilder out = new StringBuilder(source.length() + 256).append(source, 0, at).append("\n#define main vantix_main\n#line 2\n")
                .append(source, at > 0 && at < source.length() ? at + 1 : at, source.length()).append("\n#undef main\n");
        for (Missing m : missing) out.append(m.whole() ? "flat out " : "out ").append(m.kind).append(' ').append(m.name).append(";\n");
        out.append("void main() {\n");
        for (Missing m : missing) out.append("    ").append(m.name).append(" = ").append(m.kind).append("(0);\n");
        return out.append("    vantix_main();\n    gl_Position.z = (gl_Position.z + gl_Position.w) * 0.5;\n}\n").toString();
    }
}
