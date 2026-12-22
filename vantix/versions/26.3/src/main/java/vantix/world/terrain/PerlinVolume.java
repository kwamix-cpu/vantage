package vantix.world.terrain;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;

/**
 * Adds one layer of Perlin noise to a whole box of points. Everything that only depends on the height or only on x is
 * worked out once for the box instead of once for each column, and each column is done in runs that share their gradients.
 */
public final class PerlinVolume {
    private static final float[] GX = new float[256], GY = new float[256], GZ = new float[256];

    static {
        int[] g = {1, 1, 0, -1, 1, 0, 1, -1, 0, -1, -1, 0, 1, 0, 1, -1, 0, 1, 1, 0, -1, -1, 0, -1, 0, 1, 1, 0, -1, 1, 0, 1, -1, 0, -1, -1, 1, 1, 0, 0, -1, 1, -1, 1, 0, 0, -1, -1};
        for (int i = 0; i < 256; i++) {
            GX[i] = g[(i & 15) * 3];
            GY[i] = g[(i & 15) * 3 + 1];
            GZ[i] = g[(i & 15) * 3 + 2];
        }
    }

    private PerlinVolume() {}

    /** Which points of a line lie between which two gradients, and how far along. */
    public static final class Line {
        final int[] floor;
        final float[] near, blend;

        public Line(int size) {
            floor = new int[size];
            near = new float[size];
            blend = new float[size];
        }

        /** @param near how far the point counts as from the gradient before it, @param blend how far it really is */
        public void set(int i, int floor, float near, float blend) {
            this.floor[i] = floor;
            this.near[i] = near;
            this.blend[i] = Mth.smoothstep(blend);
        }
    }

    public static void add(DensityBuffer buffer, DensityVolume volume, byte[] perms, Line lx, Line ly, Line lz, float amplitude) {
        float[] out = buffer.values;
        int sx = volume.sizeX(), sy = volume.sizeY(), sz = volume.sizeZ(), index = 0;
        int[] fy = ly.floor;
        for (int k = 0; k < sz; k++) {
            int z = lz.floor[k];
            float rz = lz.near[k], az = lz.blend[k], rz1 = rz - 1.0F;
            for (int i = 0; i < sx; i++, index += sy) {
                int x = lx.floor[i], x0 = perms[x & 255], x1 = perms[x + 1 & 255];
                float rx = lx.near[i], ax = lx.blend[i], rx1 = rx - 1.0F;
                for (int from = 0, to; from < sy; from = to) {
                    int y = fy[from];
                    for (to = from + 1; to < sy && fy[to] == y; to++) ;
                    int p00 = perms[x0 + y & 255] + z, p01 = perms[x0 + y + 1 & 255] + z, p10 = perms[x1 + y & 255] + z, p11 = perms[x1 + y + 1 & 255] + z;
                    int g000 = perms[p00 & 255] & 255, g100 = perms[p10 & 255] & 255, g010 = perms[p01 & 255] & 255, g110 = perms[p11 & 255] & 255;
                    int g001 = perms[p00 + 1 & 255] & 255, g101 = perms[p10 + 1 & 255] & 255, g011 = perms[p01 + 1 & 255] & 255, g111 = perms[p11 + 1 & 255] & 255;
                    run(out, index, from, to, ly.near, ly.blend, amplitude, ax, az,
                            GX[g000] * rx + GZ[g000] * rz, GX[g100] * rx1 + GZ[g100] * rz, GX[g010] * rx + GZ[g010] * rz, GX[g110] * rx1 + GZ[g110] * rz,
                            GX[g001] * rx + GZ[g001] * rz1, GX[g101] * rx1 + GZ[g101] * rz1, GX[g011] * rx + GZ[g011] * rz1, GX[g111] * rx1 + GZ[g111] * rz1,
                            GY[g000], GY[g100], GY[g010], GY[g110], GY[g001], GY[g101], GY[g011], GY[g111]);
                }
            }
        }
    }

    private static void run(float[] out, int index, int from, int to, float[] near, float[] blend, float amplitude, float ax, float az,
                            float d000, float d100, float d010, float d110, float d001, float d101, float d011, float d111,
                            float y000, float y100, float y010, float y110, float y001, float y101, float y011, float y111) {
        for (int j = from; j < to; j++) {
            float r = near[j], s = r - 1.0F, ay = blend[j];
            float a = d000 + y000 * r, b = d100 + y100 * r, c = d010 + y010 * s, d = d110 + y110 * s;
            float e = d001 + y001 * r, f = d101 + y101 * r, g = d011 + y011 * s, h = d111 + y111 * s;
            float ab = a + ax * (b - a), cd = c + ax * (d - c), ef = e + ax * (f - e), gh = g + ax * (h - g);
            float low = ab + ay * (cd - ab), high = ef + ay * (gh - ef);
            out[index + j] += amplitude * (low + az * (high - low));
        }
    }
}
