package vantix.speed;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.SectionPos;

/** The points of interest by chunk part, with a list per chunk of the parts that have any. */
public final class PoiColumns<V> extends Long2ObjectOpenHashMap<V> {
    private final Long2ObjectOpenHashMap<Object[]> columns = new Long2ObjectOpenHashMap<>();
    public static final Object[] NONE = {};

    public Object[] column(int x, int z) { return columns.get(key(x, z)); }

    public void column(int x, int z, Object[] parts) { columns.put(key(x, z), parts); }

    private static long key(int x, int z) { return x & 0xFFFFFFFFL | (long) z << 32; }

    private void changed(long part) {
        // not there yet while the map itself is being made
        if (columns != null) columns.remove(key(SectionPos.x(part), SectionPos.z(part)));
    }

    @Override
    public V put(long part, V v) {
        changed(part);
        return super.put(part, v);
    }

    @Override
    public V remove(long part) {
        changed(part);
        return super.remove(part);
    }

    @Override
    public void clear() {
        columns.clear();
        super.clear();
    }
}
