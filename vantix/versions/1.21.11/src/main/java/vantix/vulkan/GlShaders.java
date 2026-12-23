package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.shaders.ShaderType;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The shaders of mods that use OpenGL themselves. See {@link Gl}. */
final class GlShaders {
    private static final Pattern VERSION = Pattern.compile("^\\s*#\\s*version\\s+(\\d+).*$", Pattern.MULTILINE);
    private static final Pattern SEVERAL = Pattern.compile("^([ \\t]*(?:layout\\s*\\([^)]*\\)\\s*)?uniform[ \\t]+(?:(?:lowp|mediump|highp)[ \\t]+)?\\w+)\\s+([^;{}]*[,=][^;{}]*);", Pattern.MULTILINE);
    private static final Pattern LAYOUT = Pattern.compile("^[ \\t]*layout\\s*\\([^)]*\\)\\s*(uniform\\s+(?:(?:lowp|mediump|highp)\\s+)?\\w+\\s+\\w+\\s*(?:\\[[^]]*])?\\s*;)", Pattern.MULTILINE);
    private static final Pattern MANY = Pattern.compile("^([ \\t]*uniform[ \\t]+[^;{}]*\\[)\\s*([A-Za-z_]\\w*)\\s*]", Pattern.MULTILINE);
    private static final Pattern CORNER = Pattern.compile("^[ \\t]*(?:layout\\s*\\(\\s*location\\s*=\\s*(\\d+)\\s*\\)\\s*)?in\\s+(?:(?:lowp|mediump|highp)\\s+)?\\w+\\s+(\\w+)\\s*;", Pattern.MULTILINE);
    private static final Pattern BLOCK = Pattern.compile("\\buniform\\s+(\\w+)\\s*\\{");
    private static final Pattern CUBE = Pattern.compile("\\buniform\\s+(?:(?:lowp|mediump|highp)\\s+)?samplerCube\\s+(\\w+)");

    /** One shader, as the mod wrote it. */
    private static final class Text {
        final int kind;
        String text = "";

        Text(int kind) { this.kind = kind; }
    }

    /** Where a number goes: the first of it, or one further on when there are many. */
    private record Spot(Blocks.@Nullable One one, int which, int picture) {}

    static final class Program {
        final int id;
        final List<Integer> shaders = new ArrayList<>();
        final Map<String, Integer> wanted = new HashMap<>();
        boolean works;
        final String[] texts = new String[2];
        /** The same for Vulkan. */
        String[] fitted = {};
        Map<String, Integer> corners = Map.of();
        final Map<String, Integer> names = new LinkedHashMap<>();
        final List<Spot> spots = new ArrayList<>();
        final List<String> blocks = new ArrayList<>(), cubes = new ArrayList<>();
        final List<Integer> from = new ArrayList<>();
        Blocks numbers = new Blocks(List.of());
        int[] units = {};
        long memory;
        boolean changed;
        private long given = -1;
        private @Nullable GpuBufferSlice last;
        final Map<Object, Pipe> pipes = new HashMap<>();

        Program(int id) { this.id = id; }
    }

    private final Gpu gpu;
    private final Int2ObjectOpenHashMap<Text> texts = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<Program> programs = new Int2ObjectOpenHashMap<>();
    @Nullable Program now;

    GlShaders(Gpu gpu) { this.gpu = gpu; }

    int makeShader(int kind) {
        int id = Gl.number();
        texts.put(id, new Text(kind));
        return id;
    }

    void text(int id, int count, long parts, long lengths) {
        Text t = texts.get(id);
        if (t == null) return;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < count; i++) {
            long part = MemoryUtil.memGetAddress(parts + (long) i * Long.BYTES);
            int length = lengths == 0 ? -1 : MemoryUtil.memGetInt(lengths + i * 4L);
            out.append(length < 0 ? MemoryUtil.memUTF8(part) : MemoryUtil.memUTF8(part, length));
        }
        t.text = out.toString();
    }

    void deleteShader(int id) { texts.remove(id); }

    int make() {
        int id = Gl.number();
        programs.put(id, new Program(id));
        return id;
    }

    @Nullable Program get(int id) { return programs.get(id); }

    void attach(int program, int shader) {
        Program p = programs.get(program);
        Text t = texts.get(shader);
        if (p == null || t == null) return;
        p.shaders.add(shader);
        // it may be deleted before it's all put together
        int i = t.kind == GL20C.GL_VERTEX_SHADER ? 0 : t.kind == GL20C.GL_FRAGMENT_SHADER ? 1 : -1;
        if (i >= 0) p.texts[i] = t.text;
    }

    void delete(int id) {
        Program p = programs.remove(id);
        if (p == null) return;
        if (now == p) now = null;
        clean(p);
        MemoryUtil.nmemFree(p.memory);
        p.memory = 0;
    }

    private void clean(Program p) {
        for (Pipe pipe : p.pipes.values()) gpu.work.after(pipe::close);
        p.pipes.clear();
        gpu.draws().forget();
    }

    // putting one together

    void link(int id) {
        Program p = programs.get(id);
        if (p == null) return;
        clean(p);
        p.works = false;
        for (int s : p.shaders) {
            Text t = texts.get(s);
            if (t != null && t.kind == GL20C.GL_VERTEX_SHADER) p.texts[0] = t.text;
            if (t != null && t.kind == GL20C.GL_FRAGMENT_SHADER) p.texts[1] = t.text;
        }
        if (p.texts[0] == null || p.texts[1] == null) return;
        Map<String, String> starts = new HashMap<>();
        String[] in = {simple(p.texts[0], true, starts), simple(p.texts[1], false, starts)};
        try {
            p.numbers = new Blocks(List.of(), in);
        } catch (IllegalArgumentException e) {
            vantix.Vantix.LOG.warn("A mod's shader can't be used with Vulkan", e);
            return;
        }
        String[] out = {p.numbers.fit(in[0]), p.numbers.fit(in[1])};
        if (Shader.translate(out[0], ShaderType.VERTEX, "a mod's " + id, List.of()) == null || Shader.translate(out[1], ShaderType.FRAGMENT, "a mod's " + id, List.of()) == null) return;
        p.fitted = out;
        p.corners = corners(in[0], p.wanted);
        p.names.clear();
        p.spots.clear();
        for (Blocks.One o : p.numbers.all.values()) {
            p.names.put(o.name, p.spots.size());
            for (int i = 0; i < Math.max(1, o.many); i++) p.spots.add(new Spot(o, i, -1));
        }
        for (int i = 0; i < p.numbers.pictures.size(); i++) {
            p.names.put(p.numbers.pictures.get(i), p.spots.size());
            p.spots.add(new Spot(null, 0, i));
        }
        p.units = new int[p.numbers.pictures.size()];
        p.blocks.clear();
        p.from.clear();
        p.cubes.clear();
        for (String s : in) {
            for (Matcher m = BLOCK.matcher(s); m.find(); ) if (!p.blocks.contains(m.group(1))) {
                p.blocks.add(m.group(1));
                p.from.add(0);
            }
            for (Matcher m = CUBE.matcher(s); m.find(); ) p.cubes.add(m.group(1));
        }
        MemoryUtil.nmemFree(p.memory);
        p.memory = MemoryUtil.nmemCallocChecked(1, Math.max(16, p.numbers.whole));
        p.changed = true;
        p.works = true;
        starts.forEach((name, value) -> start(p, name, value));
    }

    /** What they start with when that's written in the shader. */
    private static void start(Program p, String name, String value) {
        Blocks.One o = p.numbers.all.get(name);
        if (o == null || o.many > 0) return;
        Matcher m = Pattern.compile("(?<![\\w.])[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?|\\btrue\\b").matcher(value);
        List<Float> all = new ArrayList<>();
        while (m.find()) all.add(m.group().equals("true") ? 1F : Float.parseFloat(m.group()));
        int n = parts(o.kind);
        if (all.isEmpty() || n > 4) return;
        for (int i = 0; i < n; i++) {
            float v = all.get(all.size() == 1 ? 0 : Math.min(i, all.size() - 1));
            if (o.kind.contains("vec") && !o.kind.startsWith("vec") || o.kind.equals("int") || o.kind.equals("uint") || o.kind.equals("bool")) MemoryUtil.memPutInt(p.memory + o.at + i * 4L, (int) v);
            else MemoryUtil.memPutFloat(p.memory + o.at + i * 4L, v);
        }
    }

    /** Written the way the rest of this wants it: a version that Vulkan knows, and each number on its own line. */
    private static String simple(String text, boolean corner, Map<String, String> starts) {
        text = text.replace("\r\n", "\n");
        Matcher v = VERSION.matcher(text);
        int version = v.find() ? Integer.parseInt(v.group(1)) : 110;
        String head = "#version " + Math.max(330, version == 300 || version == 310 || version == 320 || version == 100 ? 330 : version) + "\n";
        text = version == 110 && !text.contains("#version") ? head + text : v.replaceFirst(Matcher.quoteReplacement(head.trim()));
        if (version < 130 || version == 100) {
            text = text.replaceAll("\\battribute\\b", "in").replaceAll("\\bvarying\\b", corner ? "out" : "in");
            if (!corner && text.contains("gl_FragColor")) text = text.replaceAll("\\bgl_FragColor\\b", "vantix_color").replaceFirst("\n", "\nout vec4 vantix_color;\n");
        }
        text = LAYOUT.matcher(text).replaceAll("$1");
        StringBuilder out = new StringBuilder();
        Matcher m = SEVERAL.matcher(text);
        while (m.find()) {
            StringBuilder lines = new StringBuilder();
            int depth = 0, from = 0;
            String all = m.group(2);
            for (int i = 0; i <= all.length(); i++) {
                char c = i == all.length() ? ',' : all.charAt(i);
                if (c == '(') depth++;
                else if (c == ')') depth--;
                else if (c == ',' && depth == 0) {
                    String one = all.substring(from, i);
                    from = i + 1;
                    int is = one.indexOf('=');
                    String name = (is < 0 ? one : one.substring(0, is)).trim();
                    if (is >= 0) starts.put(name, one.substring(is + 1));
                    lines.append(m.group(1)).append(' ').append(name).append(";\n");
                }
            }
            m.appendReplacement(out, Matcher.quoteReplacement(lines.toString()));
        }
        text = m.appendTail(out).toString();
        String whole = text;
        return MANY.matcher(text).replaceAll(r -> {
            Matcher size = Pattern.compile("(?:#\\s*define\\s+" + r.group(2) + "\\s+|\\bconst\\s+int\\s+" + r.group(2) + "\\s*=\\s*)(\\d+)").matcher(whole);
            return Matcher.quoteReplacement(r.group(1) + (size.find() ? size.group(1) : r.group(2)) + "]");
        });
    }

    private static Map<String, Integer> corners(String text, Map<String, Integer> wanted) {
        Map<String, Integer> out = new LinkedHashMap<>();
        List<String> free = new ArrayList<>();
        for (Matcher m = CORNER.matcher(text); m.find(); ) {
            if (m.group(1) != null) out.put(m.group(2), Integer.parseInt(m.group(1)));
            else if (wanted.containsKey(m.group(2))) out.put(m.group(2), wanted.get(m.group(2)));
            else free.add(m.group(2));
        }
        int next = 0;
        for (String name : free) {
            while (out.containsValue(next)) next++;
            out.put(name, next);
        }
        return out;
    }

    // numbers

    int where(int program, String name) {
        Program p = programs.get(program);
        if (p == null) return -1;
        int many = name.indexOf('[');
        Integer at = p.names.get(many < 0 ? name : name.substring(0, many));
        if (at == null) return -1;
        return many < 0 ? at : at + Integer.parseInt(name.substring(many + 1, name.indexOf(']')));
    }

    int block(int program, String name) {
        Program p = programs.get(program);
        return p == null ? -1 : p.blocks.indexOf(name);
    }

    private static int parts(String kind) {
        char c = kind.charAt(kind.length() - 1);
        return kind.startsWith("mat") ? (c - '0') * (c - '0') : c >= '2' && c <= '4' ? c - '0' : 1;
    }

    /** Sets some of the same kind, one after the other, each made of this many parts. */
    void set(@Nullable Program p, int at, int count, int parts, boolean points, long from) {
        if (p == null || at < 0 || at >= p.spots.size()) return;
        Spot s = p.spots.get(at);
        if (s.one == null) {
            p.units[s.picture] = Math.clamp(MemoryUtil.memGetInt(from), 0, Gl.UNITS - 1);
            return;
        }
        Blocks.One o = s.one;
        boolean bits = o.kind.startsWith("b"), whole = bits || o.kind.startsWith("i") || o.kind.startsWith("u");
        int n = Math.min(parts, parts(o.kind));
        count = Math.min(count, Math.max(1, o.many) - s.which);
        for (int c = 0; c < count; c++) for (int i = 0; i < n; i++) {
            long a = from + ((long) c * parts + i) * 4, b = p.memory + o.at + (s.which + c) * 16L + i * 4L;
            if (bits) MemoryUtil.memPutInt(b, points ? MemoryUtil.memGetFloat(a) != 0 ? 1 : 0 : MemoryUtil.memGetInt(a) != 0 ? 1 : 0);
            else if (points && whole) MemoryUtil.memPutInt(b, (int) MemoryUtil.memGetFloat(a));
            else if (!points && !whole) MemoryUtil.memPutFloat(b, MemoryUtil.memGetInt(a));
            else MemoryUtil.memPutInt(b, MemoryUtil.memGetInt(a));
        }
        p.changed = true;
    }

    /** The same for square tables of numbers, whose columns all start where four numbers would. */
    void table(@Nullable Program p, int at, int count, int size, boolean turned, long from) {
        if (p == null || at < 0 || at >= p.spots.size() || p.spots.get(at).one == null) return;
        Spot s = p.spots.get(at);
        if (!s.one.kind.equals("mat" + size)) return;
        count = Math.min(count, Math.max(1, s.one.many) - s.which);
        for (int c = 0; c < count; c++) for (int x = 0; x < size; x++) for (int y = 0; y < size; y++) {
            long to = p.memory + s.one.at + ((s.which + c) * size + x) * 16L + y * 4L;
            MemoryUtil.memPutInt(to, MemoryUtil.memGetInt(from + (c * size * size + (turned ? y * size + x : x * size + y)) * 4L));
        }
        p.changed = true;
    }

    /** The numbers as they are now, for the next draw. */
    @Nullable GpuBufferSlice give(Program p) {
        if (p.numbers.whole == 0) return null;
        if (p.changed || p.given != gpu.work.now) {
            p.last = gpu.numbers().put(p.memory, p.numbers.whole);
            p.given = gpu.work.now;
            p.changed = false;
        }
        return p.last;
    }
}
