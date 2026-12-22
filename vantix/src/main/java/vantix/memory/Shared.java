package vantix.memory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Small things that are the same for many blocks, kept once. */
public final class Shared {
    private Shared() {}

    private static final Map<List<?>, Object[]> VALUES = new HashMap<>();
    private static final Map<Integer, boolean[]> FLAGS = new HashMap<>();

    static synchronized Object[] values(List<?> possible) {
        Object[] same = VALUES.get(possible);
        // an equal list can still hold other objects, and those have to stay the ones the property gives
        if (same != null && same(same, possible)) return same;
        Object[] own = possible.toArray();
        if (same == null) VALUES.put(possible, own);
        return own;
    }

    private static boolean same(Object[] a, List<?> b) {
        for (int i = 0; i < a.length; i++) if (a[i] != b.get(i)) return false;
        return true;
    }

    public static synchronized boolean[] flags(boolean[] flags) {
        if (flags.length > 30) return flags;
        int key = 1 << flags.length;
        for (int i = 0; i < flags.length; i++) if (flags[i]) key |= 1 << i;
        boolean[] same = FLAGS.putIfAbsent(key, flags);
        return same == null ? flags : same;
    }
}
