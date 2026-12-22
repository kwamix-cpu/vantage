package vantix.speed;

import java.util.AbstractSet;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Set;

/** The tags of a block, an item and so on. Looks a tag up by which object it is instead of comparing its whole name. */
public final class TagSet<T> extends AbstractSet<T> {
    private final T[] all;
    private final Object[] table;
    private final int mask;
    private final boolean one;

    @SuppressWarnings("unchecked")
    public TagSet(Set<T> from) {
        all = (T[]) from.toArray();
        int size = 4;
        while (size < all.length * 3) size <<= 1;
        table = new Object[size];
        mask = size - 1;
        boolean sure = true;
        for (T t : all) {
            sure &= ((Object) t) instanceof TagNotes n && n.vantix$one();
            int i = spot(t);
            while (table[i] != null) i = i + 1 & mask;
            table[i] = t;
        }
        one = sure;
    }

    private int spot(Object o) {
        int h = System.identityHashCode(o);
        return (h ^ h >>> 13) & mask;
    }

    @Override
    public boolean contains(Object o) {
        int i = spot(o);
        for (Object t; (t = table[i]) != null; i = i + 1 & mask) {
            if (t == o) return true;
        }
        if (one && o instanceof TagNotes n && n.vantix$one()) return false;
        for (T t : all) {
            if (t.equals(o)) return true;
        }
        return false;
    }

    @Override public Iterator<T> iterator() { return Arrays.asList(all).iterator(); }

    @Override public int size() { return all.length; }
}
