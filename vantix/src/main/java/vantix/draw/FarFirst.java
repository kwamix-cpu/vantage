package vantix.draw;

import it.unimi.dsi.fastutil.ints.Int2FloatFunction;
import java.util.Arrays;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Sorts things from far to near, with the ones that are as far in the order they came. */
public final class FarFirst {
    private FarFirst() {}

    /** The distance goes into the high half of a number and the place into the low half, so plain numbers are sorted. */
    private static long key(float far, int i) {
        int bits = Float.floatToIntBits(far);
        // now a bigger number stands for something nearer, also for distances below zero
        bits = bits < 0 ? bits & 0x7FFFFFFF : ~bits;
        return (long) bits << 32 | i;
    }

    public static int[] order(int n, Int2FloatFunction far) {
        long[] keys = new long[n];
        boolean sorted = true;
        for (int i = 0; i < n; i++) {
            keys[i] = key(far.get(i), i);
            if (i > 0 && keys[i] < keys[i - 1]) sorted = false;
        }
        if (!sorted) Arrays.sort(keys);
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = (int) keys[i];
        return order;
    }

    @SuppressWarnings("unchecked")
    public static <T> void sort(List<T> list, ToDoubleFunction<? super T> far) {
        int n = list.size();
        if (n < 2) return;
        Object[] all = list.toArray();
        int[] order = order(n, i -> (float) far.applyAsDouble((T) all[i]));
        for (int i = 0; i < n; i++) if (order[i] != i) list.set(i, (T) all[order[i]]);
    }
}
