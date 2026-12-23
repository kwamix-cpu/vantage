package vantix.draw;

import vantix.perf.Performance;

import java.util.function.IntSupplier;

/** The light on a chest, bell and the like. It's looked up again only after something near anything changed, or a second later. */
public interface Lit {
    /** Goes up with every change to blocks and light. */
    final class Changes {
        private static int count;

        private Changes() {}

        public static void add() { count++; }
    }

    final class Light {
        private static final int KEEP = 20;
        private int light, tick, change;
        private boolean known;

        public int get(IntSupplier look) {
            int now = Performance.ticks(), age = now - tick;
            if (!known || age != 0 && (change != Changes.count || age < 0 || age >= KEEP)) {
                light = look.getAsInt();
                tick = now;
                change = Changes.count;
                known = true;
            }
            return light;
        }
    }

    Light vantix$light();

    /** The brighter of its own light and that of the chest next to it. */
    Light vantix$both();
}
