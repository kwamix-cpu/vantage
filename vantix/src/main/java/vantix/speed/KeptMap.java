package vantix.speed;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/** A map by chunk that has the last answers at hand, for things every block and mob asks each tick. */
public final class KeptMap<V> extends Long2ObjectOpenHashMap<V> {
    private static final int SIZE = 256;
    private final long[] keys = new long[SIZE];
    private final Object[] kept = new Object[SIZE];

    private static int spot(long k) { return (int) k & 15 | (int) (k >>> 32) << 4 & 240; }

    @SuppressWarnings("unchecked")
    @Override
    public V get(long k) {
        int i = spot(k);
        Object v = kept[i];
        if (v != null && keys[i] == k) return (V) v;
        V got = super.get(k);
        keys[i] = k;
        kept[i] = got;
        return got;
    }

    @Override
    public V put(long k, V v) {
        // not there yet while the map itself is being made
        if (kept != null) kept[spot(k)] = null;
        return super.put(k, v);
    }

    @Override
    public V remove(long k) {
        kept[spot(k)] = null;
        return super.remove(k);
    }

    @Override
    public void clear() {
        java.util.Arrays.fill(kept, null);
        super.clear();
    }
}
