package vantix.draw;

import org.jspecify.annotations.Nullable;
import vantix.still.Shaders;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * What OpenGL was told since the current round of drawing began. The game says everything again for every single draw,
 * though from one to the next mostly one thing changes. What was said outside of a round, by other mods for example,
 * isn't trusted: every round starts with nothing known.
 */
public final class Told {
    private Told() {}

    private static final int ORDER = 34963;

    private static boolean drawing, targets;
    private static int array, order, x, y, width, height;

    /** The last draw, and whether something else was put in place since. */
    private static @Nullable Object round, program;
    private static boolean touched;
    private static final Map<String, Object> CHANGED = new HashMap<>();

    public static void start() {
        forget();
        drawing = true;
    }

    public static void end() {
        forget();
        drawing = false;
    }

    private static void forget() {
        targets = false;
        array = order = width = -1;
        round = program = null;
    }

    /** What the next draws read their corners from isn't known any more. */
    public static void forgetArrays() { array = order = -1; }

    public static boolean array(int id) {
        if (drawing && id == array) return false;
        array = id;
        order = -1;
        return true;
    }

    public static boolean buffer(int kind, int id) {
        if (kind != ORDER) return true;
        if (drawing && id == order) return false;
        order = id;
        return true;
    }

    public static boolean scissor(int x, int y, int width, int height) {
        if (drawing && x == Told.x && y == Told.y && width == Told.width && height == Told.height) return false;
        Told.x = x;
        Told.y = y;
        Told.width = width;
        Told.height = height;
        return true;
    }

    /** Which pictures are drawn to stays the same for a whole round. */
    public static boolean targets() {
        if (drawing && targets && !Shaders.inUse()) return false;
        return targets = true;
    }

    /** A texture or a program was put in place. */
    public static void touch() { touched = true; }

    /** A draw has everything it needs. */
    public static void ready(Object round, Object program) {
        Told.round = round;
        Told.program = program;
        touched = false;
    }

    /** Of all that a program reads, what has to be told again for this draw. */
    @SuppressWarnings("unchecked")
    public static <T> Map<String, T> changed(Map<String, T> all, Set<String> dirty, Object round, Object program) {
        if (touched || !drawing || round != Told.round || program != Told.program || dirty.size() >= all.size() || Shaders.inUse()) return all;
        if (dirty.isEmpty()) return Map.of();
        CHANGED.clear();
        for (String name : dirty) {
            T one = all.get(name);
            if (one != null) CHANGED.put(name, one);
        }
        return (Map<String, T>) CHANGED;
    }
}
