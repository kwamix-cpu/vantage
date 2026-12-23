package vantix.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;

import java.lang.ref.WeakReference;

/**
 * Grass, leaves and water take the average colour of the blocks around them, 25 with the game's own setting. Blocks next
 * to each other share nearly all of those, so once a few in the same layer of a chunk have asked, the whole layer is
 * worked out by moving a window over it. The numbers come out the same. Each thread that builds chunks has its own.
 */
public final class Tints {
    private static final class Layer {
        long chunk;
        int y, reach, age, asked;
        ColorResolver what;
        boolean full;
        final int[] colors = new int[256];
    }

    private static final int KINDS = 4, ENOUGH = 3;
    private static final ThreadLocal<Tints> MINE = ThreadLocal.withInitial(Tints::new);
    /** Goes up whenever the game forgets its colours, as when a chunk comes in. */
    private static volatile int age;

    private final Layer[] layers = new Layer[16 * KINDS];
    private final ColorResolver[] kinds = new ColorResolver[KINDS];
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    private WeakReference<Level> level = new WeakReference<>(null);
    private int next;
    /** The colours a layer needs, and their sums along x, for red, green and blue. */
    private int[] red = {}, green = {}, blue = {};

    public static synchronized void forget() { age++; }

    /** The colour here, or 0 if the game should work it out itself. */
    public static int at(Level level, BlockPos pos, ColorResolver what, int reach) {
        return MINE.get().find(level, pos.getX(), pos.getY(), pos.getZ(), what, reach);
    }

    private int find(Level in, int x, int y, int z, ColorResolver what, int reach) {
        if (level.get() != in) {
            level = new WeakReference<>(in);
            for (Layer l : layers) if (l != null) l.what = null;
        }
        int i = (y & 15) * KINDS + kind(what);
        Layer l = layers[i];
        if (l == null) l = layers[i] = new Layer();
        long chunk = (long) (z >> 4) << 32 | x >> 4 & 0xFFFFFFFFL;
        int now = age;
        if (l.what != what || l.chunk != chunk || l.y != y || l.reach != reach || l.age != now) {
            l.what = what;
            l.chunk = chunk;
            l.y = y;
            l.reach = reach;
            l.age = now;
            l.asked = 0;
            l.full = false;
        }
        if (!l.full) {
            if (l.asked++ < ENOUGH) return 0;
            fill(in, l, x & ~15, z & ~15);
            l.full = true;
        }
        return l.colors[(z & 15) << 4 | x & 15];
    }

    private int kind(ColorResolver what) {
        for (int i = 0; i < KINDS; i++) if (kinds[i] == what) return i;
        int i = next++ & KINDS - 1;
        kinds[i] = what;
        return i;
    }

    private void fill(Level in, Layer l, int x0, int z0) {
        int reach = l.reach, side = reach * 2 + 1, wide = 16 + reach * 2, count = side * side;
        if (red.length < wide * 16) {
            red = new int[wide * 16];
            green = new int[wide * 16];
            blue = new int[wide * 16];
        }
        int[] row = new int[wide];
        for (int z = 0; z < wide; z++) {
            for (int x = 0; x < wide; x++) {
                int bx = x0 - reach + x, bz = z0 - reach + z;
                row[x] = l.what.getColor(in.getBiome(at.set(bx, l.y, bz)).value(), bx, bz);
            }
            int r = 0, g = 0, b = 0;
            for (int x = 0; x < wide; x++) {
                int c = row[x];
                r += c >> 16 & 255;
                g += c >> 8 & 255;
                b += c & 255;
                if (x >= side) {
                    c = row[x - side];
                    r -= c >> 16 & 255;
                    g -= c >> 8 & 255;
                    b -= c & 255;
                }
                if (x >= side - 1) {
                    int i = z * 16 + x - side + 1;
                    red[i] = r;
                    green[i] = g;
                    blue[i] = b;
                }
            }
        }
        for (int x = 0; x < 16; x++) {
            int r = 0, g = 0, b = 0;
            for (int z = 0; z < wide; z++) {
                int i = z * 16 + x;
                r += red[i];
                g += green[i];
                b += blue[i];
                if (z >= side) {
                    i -= side * 16;
                    r -= red[i];
                    g -= green[i];
                    b -= blue[i];
                }
                if (z >= side - 1) l.colors[(z - side + 1) << 4 | x] = vantix.compat.Mc.BLEND_ALPHA | r / count << 16 | g / count << 8 | b / count;
            }
        }
    }
}
