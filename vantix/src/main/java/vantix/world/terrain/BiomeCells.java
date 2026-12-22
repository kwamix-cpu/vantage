package vantix.world.terrain;

import net.minecraft.core.Holder;
import net.minecraft.util.LinearCongruentialGenerator;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;

/**
 * The biome of every block of one chunk while its surface is made. The game gives each block the biome of the nearest of
 * the eight points around it, after moving those points a little. Here the points are looked up and moved once instead of
 * for every block, and where all eight have the same biome nothing needs to be measured.
 */
public final class BiomeCells {
    /** Where the biome of each point comes from. */
    @FunctionalInterface
    public interface Points { Holder<Biome> at(int x, int y, int z); }

    private static final int WIDE = 6;

    private final BiomeManager biomes;
    private final Points source;
    private final long seed;
    private final int x0, y0, z0, tall;
    private final Holder<Biome>[] points;
    /** The one biome of a cell, or null when it has several or hasn't been looked at. */
    private final Holder<Biome>[] only;
    private final boolean[] mixed;
    /** How far each point is moved, three numbers a point, made a layer at a time. */
    private final double[][] moved;

    @SuppressWarnings("unchecked")
    public BiomeCells(BiomeManager biomes, Points source, long seed, int minX, int minY, int minZ, int height) {
        this.biomes = biomes;
        this.source = source;
        this.seed = seed;
        x0 = (minX - 2) >> 2;
        y0 = (minY - 2) >> 2;
        z0 = (minZ - 2) >> 2;
        tall = ((minY + height + 1) >> 2) + 2 - y0;
        points = new Holder[WIDE * WIDE * tall];
        only = new Holder[WIDE * WIDE * tall];
        mixed = new boolean[WIDE * WIDE * tall];
        moved = new double[tall][];
    }

    public Holder<Biome> at(int x, int y, int z) {
        int ax = x - 2, ay = y - 2, az = z - 2;
        int cx = (ax >> 2) - x0, cy = (ay >> 2) - y0, cz = (az >> 2) - z0;
        if (cx < 0 || cy < 0 || cz < 0 || cx >= WIDE - 1 || cy >= tall - 1 || cz >= WIDE - 1)
            return biomes.getBiome(new net.minecraft.core.BlockPos(x, y, z));
        int cell = (cy * WIDE + cx) * WIDE + cz;
        Holder<Biome> one = only[cell];
        if (one != null) return one;
        if (!mixed[cell]) {
            one = point(cx, cy, cz);
            boolean same = true;
            for (int i = 1; i < 8 && same; i++) same = point(cx + (i >> 2), cy + (i >> 1 & 1), cz + (i & 1)) == one;
            if (same) return only[cell] = one;
            mixed[cell] = true;
        }
        return nearest(cx, cy, cz, (ax & 3) / 4.0, (ay & 3) / 4.0, (az & 3) / 4.0);
    }

    private Holder<Biome> nearest(int cx, int cy, int cz, double fx, double fy, double fz) {
        int best = 0;
        double least = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 8; i++) {
            int dx = i >> 2, dy = i >> 1 & 1, dz = i & 1;
            double[] layer = layer(cy + dy);
            int p = ((cx + dx) * WIDE + cz + dz) * 3;
            double x = fx - dx + layer[p], y = fy - dy + layer[p + 1], z = fz - dz + layer[p + 2];
            double far = z * z + y * y + x * x;
            if (least > far) {
                least = far;
                best = i;
            }
        }
        return point(cx + (best >> 2), cy + (best >> 1 & 1), cz + (best & 1));
    }

    private Holder<Biome> point(int px, int py, int pz) {
        int i = (py * WIDE + px) * WIDE + pz;
        Holder<Biome> b = points[i];
        return b != null ? b : (points[i] = source.at(x0 + px, y0 + py, z0 + pz));
    }

    private double[] layer(int py) {
        double[] l = moved[py];
        if (l != null) return l;
        l = new double[WIDE * WIDE * 3];
        int y = y0 + py;
        for (int px = 0, i = 0; px < WIDE; px++) {
            int x = x0 + px;
            for (int pz = 0; pz < WIDE; pz++, i += 3) {
                int z = z0 + pz;
                long r = LinearCongruentialGenerator.next(seed, x);
                r = LinearCongruentialGenerator.next(r, y);
                r = LinearCongruentialGenerator.next(r, z);
                r = LinearCongruentialGenerator.next(r, x);
                r = LinearCongruentialGenerator.next(r, y);
                r = LinearCongruentialGenerator.next(r, z);
                l[i] = shift(r);
                r = LinearCongruentialGenerator.next(r, seed);
                l[i + 1] = shift(r);
                r = LinearCongruentialGenerator.next(r, seed);
                l[i + 2] = shift(r);
            }
        }
        return moved[py] = l;
    }

    private static double shift(long r) {
        return ((r >> 24 & 1023) / 1024.0 - 0.5) * 0.9;
    }
}
