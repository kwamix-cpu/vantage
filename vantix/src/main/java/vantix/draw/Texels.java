package vantix.draw;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;

/** Buffers that shaders read like a texture. A texture keeps its buffer, so it's told which one only when that changes. */
public final class Texels {
    private Texels() {}

    private static final int KIND = 35882;
    private static final Int2IntOpenHashMap INSIDE = new Int2IntOpenHashMap();
    private static int now;

    static { INSIDE.defaultReturnValue(-1); }

    public static void bound(int kind, int texture) { if (kind == KIND) now = texture; }

    /** Whether the texture in place doesn't have the buffer yet. */
    public static boolean put(int buffer) { return now == 0 || INSIDE.put(now, buffer) != buffer; }

    public static void textureGone(int texture) { INSIDE.remove(texture); }

    /** Its number may be given to another one. */
    public static void bufferGone(int buffer) {
        if (INSIDE.containsValue(buffer)) INSIDE.values().removeIf(inside -> inside == buffer);
    }
}
