package vantix.vulkan;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A translated shader. The compiler numbers what goes in and out of each shader on its own, OpenGL goes by the names.
 * So this looks for the names, and puts the numbers in that belong to them.
 */
final class Spirv {
    private static final int NAME = 5, TYPE_IMAGE = 25, TYPE_SAMPLED = 27, TYPE_POINTER = 32, TYPE_INT = 21, TYPE_VECTOR = 23, VARIABLE = 59, DECORATE = 71;
    private static final int BUILT_IN = 11, LOCATION = 30, BINDING = 33, SET = 34;
    static final int UNIFORM_CONSTANT = 0, IN = 1, UNIFORM = 2, OUT = 3;
    private static final int DIM_BUFFER = 5;

    /** The words of it. */
    final int[] code;
    final List<Thing> things = new ArrayList<>();

    /** Something a shader gets or gives. Where its numbers are in the code, or 0. */
    static final class Thing {
        final String name;
        final int storage;
        /** Whether it's a buffer read like a texture. */
        final boolean texels;
        /** What it's made of: 0 for numbers with a point, 1 for whole ones, 2 for whole ones that are never below 0. */
        final int numbers;
        private final int location, binding, set;

        Thing(String name, int storage, boolean texels, int numbers, int location, int binding, int set) {
            this.name = name;
            this.storage = storage;
            this.texels = texels;
            this.numbers = numbers;
            this.location = location;
            this.binding = binding;
            this.set = set;
        }
    }

    Spirv(ByteBuffer bytes) {
        IntBuffer words = bytes.order(ByteOrder.nativeOrder()).asIntBuffer();
        code = new int[words.remaining()];
        words.get(code);
        read();
    }

    Spirv(int[] code) {
        this.code = code;
        read();
    }

    private void read() {
        Map<Integer, String> names = new HashMap<>();
        Map<Integer, int[]> types = new HashMap<>(), marks = new HashMap<>();
        List<int[]> variables = new ArrayList<>();
        for (int i = 5; i < code.length; ) {
            int size = code[i] >>> 16, what = code[i] & 0xFFFF;
            if (size == 0) throw new IllegalArgumentException("Not a shader");
            switch (what) {
                case NAME -> names.put(code[i + 1], text(i + 2, i + size));
                case DECORATE -> {
                    int mark = code[i + 2];
                    int slot = mark == LOCATION ? 0 : mark == BINDING ? 1 : mark == SET ? 2 : mark == BUILT_IN ? 3 : -1;
                    if (slot >= 0) marks.computeIfAbsent(code[i + 1], k -> new int[4])[slot] = i + 3;
                }
                case TYPE_IMAGE -> types.put(code[i + 1], new int[]{what, code[i + 2], code[i + 3]});
                case TYPE_SAMPLED, TYPE_VECTOR -> types.put(code[i + 1], new int[]{what, code[i + 2]});
                case TYPE_POINTER -> types.put(code[i + 1], new int[]{what, code[i + 3]});
                case TYPE_INT -> types.put(code[i + 1], new int[]{what, code[i + 3]});
                case VARIABLE -> variables.add(new int[]{code[i + 1], code[i + 2], code[i + 3]});
                default -> {}
            }
            i += size;
        }
        for (int[] v : variables) {
            int storage = v[2];
            if (storage != UNIFORM_CONSTANT && storage != IN && storage != UNIFORM && storage != OUT) continue;
            int[] mark = marks.getOrDefault(v[1], new int[4]);
            int type = types.get(v[0])[1];
            // the ones every shader has, like where the corner ends up
            if (mark[3] != 0 || (storage == IN || storage == OUT) && mark[0] == 0) continue;
            // a block goes by its own name, not by the one it has in the shader
            String name = names.getOrDefault(storage == UNIFORM ? type : v[1], "");
            boolean texels = false;
            int[] t = types.get(type);
            if (t != null && t[0] == TYPE_SAMPLED) t = types.get(t[1]);
            if (t != null && t[0] == TYPE_IMAGE) {
                texels = t[2] == DIM_BUFFER;
                t = types.get(t[1]);
            }
            if (t != null && t[0] == TYPE_VECTOR) t = types.get(t[1]);
            things.add(new Thing(name, storage, texels, t == null || t[0] != TYPE_INT ? 0 : t[1] != 0 ? 1 : 2, mark[0], mark[1], mark[2]));
        }
    }

    private String text(int from, int to) {
        StringBuilder out = new StringBuilder();
        for (int i = from; i < to; i++) for (int shift = 0; shift < 32; shift += 8) {
            int c = code[i] >>> shift & 255;
            if (c == 0) return out.toString();
            out.append((char) c);
        }
        return out.toString();
    }

    int location(Thing t) { return code[t.location]; }

    void location(Thing t, int to) { code[t.location] = to; }

    void binding(Thing t, int to) {
        if (t.binding != 0) code[t.binding] = to;
        if (t.set != 0) code[t.set] = 0;
    }

    Thing find(int storage, String name) {
        for (Thing t : things) if (t.storage == storage && t.name.equals(name)) return t;
        return null;
    }
}
