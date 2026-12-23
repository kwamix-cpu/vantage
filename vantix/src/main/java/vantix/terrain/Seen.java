package vantix.terrain;

import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.SectionPos;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * Which sections can be seen, for the particles: those in a cave below you or behind a hill needn't be drawn. It's what
 * the search for the chunks found anyway. Only looked up when there are particles, and once for all that are together.
 */
public final class Seen {
    private Seen() {}

    /** Models and particles may stick out of their section by this much. */
    private static final double OUT = 1;

    private static ViewArea area;
    private static List<RenderSection> list;
    private static Look look;
    private static int[] marks = new int[0];
    private static int round;
    private static boolean ready;
    /** The section asked about last, and whether it can be seen. Several threads may ask, so both are kept as one. */
    private record Last(long key, boolean seen) {}
    private static @Nullable Last last;

    static { vantix.memory.Leaving.remember(Seen::forget); }

    /** The chunks to draw were worked out again. */
    static void changed(ViewArea in, List<RenderSection> sections, Look found) {
        area = in;
        list = sections;
        look = found;
        ready = false;
        last = null;
    }

    /** Forgets the world, so that nothing of it is kept. */
    public static void forget() { changed(null, null, null); }

    /** Called before other threads ask. */
    public static void prepare() { if (area != null && Switch.on && !ready) mark(); }

    /** Whether something small at this place may be seen. */
    public static boolean at(double x, double y, double z) {
        if (area == null || !Switch.on) return true;
        int sx = SectionPos.blockToSectionCoord(x), sy = SectionPos.blockToSectionCoord(y), sz = SectionPos.blockToSectionCoord(z);
        if (section(sx, sy, sz)) return true;
        int x0 = SectionPos.blockToSectionCoord(x - OUT), x1 = SectionPos.blockToSectionCoord(x + OUT);
        int y0 = SectionPos.blockToSectionCoord(y - OUT), y1 = SectionPos.blockToSectionCoord(y + OUT);
        int z0 = SectionPos.blockToSectionCoord(z - OUT), z1 = SectionPos.blockToSectionCoord(z + OUT);
        if (x0 == x1 && y0 == y1 && z0 == z1) return false;
        for (int i = x0; i <= x1; i++) for (int j = y0; j <= y1; j++) for (int k = z0; k <= z1; k++) if (section(i, j, k)) return true;
        return false;
    }

    private static boolean section(int x, int y, int z) {
        long key = SectionPos.asLong(x, y, z);
        Last was = last;
        if (was != null && key == was.key) return was.seen;
        if (!ready) mark();
        RenderSection s = area.getRenderSection(key);
        // where there's no section there's nothing to be behind of either
        boolean seen = s == null || s.index < marks.length && marks[s.index] == round;
        last = new Last(key, seen);
        return seen;
    }

    private static void mark() {
        ready = true;
        round++;
        for (int i = 0, n = list.size(); i < n; i++) {
            RenderSection s = list.get(i);
            if (!look.sees(s)) continue;
            if (s.index >= marks.length) marks = Arrays.copyOf(marks, Math.max(s.index + 1, Math.max(4096, marks.length * 2)));
            marks[s.index] = round;
        }
    }
}
