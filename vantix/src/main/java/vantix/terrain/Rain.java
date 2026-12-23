package vantix.terrain;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.lang.ref.WeakReference;
import java.util.Arrays;

/**
 * Rain and snow are drawn as columns around you, and the game looks up every column's biome and light again for each frame.
 * Here a column's light is looked up once a tick, and what falls there every half second.
 */
public final class Rain {
    /** The game draws at most 21 columns in a row, so two columns in view never share a place. */
    private static final int ROW = 32;
    private static final int KEEP = 10;

    private static final Column[] COLUMNS = new Column[ROW * ROW];
    private static WeakReference<Level> level = new WeakReference<>(null);

    private static final class Column {
        int x, z, y, lightY, light;
        int madeAt = Integer.MIN_VALUE, litAt = Integer.MIN_VALUE;
        Biome.Precipitation falls;
    }

    private Rain() {}

    /** Ticks you have been in this world. They go on when the world's own time stands still. */
    public static int now() {
        var player = Minecraft.getInstance().player;
        return player == null ? 0 : player.tickCount;
    }

    /** What falls here, or null if it has to be looked up. */
    public static Biome.Precipitation falls(Level in, BlockPos pos) {
        Column c = column(in, pos);
        int age = now() - c.madeAt;
        return c.falls != null && c.y == pos.getY() && age >= 0 && age < KEEP ? c.falls : null;
    }

    public static Biome.Precipitation falls(Level in, BlockPos pos, Biome.Precipitation falls) {
        Column c = column(in, pos);
        c.y = pos.getY();
        // columns are looked up again at different times, so that no frame has to do them all
        c.madeAt = now() - (pos.getX() * 7 + pos.getZ() * 3 & 3);
        return c.falls = falls;
    }

    /** True if this column's light was looked up in this tick, see {@link #light(Level, BlockPos)}. */
    public static boolean isLit(Level in, BlockPos pos) {
        Column c = column(in, pos);
        return c.litAt == now() && c.lightY == pos.getY();
    }

    public static int light(Level in, BlockPos pos) { return column(in, pos).light; }

    public static int light(Level in, BlockPos pos, int light) {
        Column c = column(in, pos);
        c.lightY = pos.getY();
        c.litAt = now();
        return c.light = light;
    }

    private static Column column(Level in, BlockPos pos) {
        if (!level.refersTo(in)) {
            Arrays.fill(COLUMNS, null);
            level = new WeakReference<>(in);
        }
        int x = pos.getX(), z = pos.getZ(), at = (x & ROW - 1) * ROW + (z & ROW - 1);
        Column c = COLUMNS[at];
        if (c == null) c = COLUMNS[at] = new Column();
        if (c.x != x || c.z != z) {
            c.x = x;
            c.z = z;
            c.falls = null;
            c.litAt = Integer.MIN_VALUE;
        }
        return c;
    }
}
