package vantix.text;

import org.jspecify.annotations.Nullable;

import java.util.function.ToIntFunction;

/** How wide lines of text are. Menus and other mods' HUDs ask for the same few hundred over and over. */
public final class Widths {
    private static final int PLACES = 1 << 11, LONGEST = 128;
    /** Goes up when a line may have a new width: other fonts, or another font setting. */
    private static volatile int fonts;

    private final @Nullable String[] lines = new String[PLACES];
    private final int[] widths = new int[PLACES];
    private int made = fonts;

    public static void newFonts() { fonts++; }

    /** Only for the game's own thread. */
    public int width(String line, ToIntFunction<String> measure) {
        if (line.length() > LONGEST) return measure.applyAsInt(line);
        if (made != fonts) {
            made = fonts;
            java.util.Arrays.fill(lines, null);
        }
        int at = line.hashCode() * 0x9E3779B9 >>> 21; // 2048 places
        if (line.equals(lines[at])) return widths[at];
        int width = measure.applyAsInt(line);
        lines[at] = line;
        return widths[at] = width;
    }
}
