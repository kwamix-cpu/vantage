package vantix.perf;

/** On every setting of the game: whether it's the brightness. */
public interface Brightness {
    boolean vantix$brightness();

    static boolean is(Object setting) { return ((Brightness) setting).vantix$brightness(); }
}
