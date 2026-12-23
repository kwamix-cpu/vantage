package vantix.vk;

/** Pieces of buffers that are read or written before the next wait. There are few of them, so they're simply looked through. */
public final class Spans {
    private static final int MOST = 64;

    private final long[] buffer = new long[MOST], from = new long[MOST], to = new long[MOST];
    private final boolean[] written = new boolean[MOST];
    private int count;

    public void clear() { count = 0; }

    /** There may be no room for another two. */
    public boolean full() { return count > MOST - 2; }

    public void add(long in, long start, long end, boolean writes) {
        int last = count - 1;
        // Uploads often follow each other.
        if (last >= 0 && buffer[last] == in && written[last] == writes && to[last] == start) {
            to[last] = end;
            return;
        }
        buffer[count] = in;
        from[count] = start;
        to[count] = end;
        written[count++] = writes;
    }

    /** Whether this can't be done at the same time as what's here. Two can read the same. */
    public boolean meets(long in, long start, long end, boolean writes) {
        for (int i = 0; i < count; i++) if (buffer[i] == in && start < to[i] && from[i] < end && (writes || written[i])) return true;
        return false;
    }
}
