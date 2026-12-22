package vantix.draw;

import org.jspecify.annotations.Nullable;

/** Something vertices go to that takes many at once, already written the way they lie in memory (2.0.0-beta.6). */
public interface Corners {
    /** Whether what's behind it takes them too. */
    default boolean vantix$ready() { return true; }

    /** With the format of the vertices, which this may turn into another. */
    void vantix$add(long from, int corners, int stride, Object format);

    /** Room for that many in its own format, to be written before anything else is. */
    default long vantix$room(int corners) { throw new UnsupportedOperationException(); }

    static boolean takes(@Nullable Object to) { return to instanceof Corners c && c.vantix$ready(); }
}
