package vantix.vulkan;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

/** Numbers for the names of what shaders read, to not look names up for every draw. */
final class Names {
    private Names() {}

    private static final Object2IntOpenHashMap<String> ALL = new Object2IntOpenHashMap<>();

    static { ALL.defaultReturnValue(-1); }

    static synchronized int of(String name) {
        int i = ALL.getInt(name);
        if (i < 0) ALL.put(name, i = ALL.size());
        return i;
    }
}
