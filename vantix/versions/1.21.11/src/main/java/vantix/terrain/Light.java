package vantix.terrain;

import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import vantix.world.BlockLight;

/** Lights the corners of a face the way the game does, from the blocks in {@link Around}. */
final class Light {
    /** For each side: the four directions next to it, two and two opposite. */
    private static final int[][] NEXT = {{4, 5, 2, 3}, {5, 4, 2, 3}, {1, 0, 5, 4}, {4, 5, 0, 1}, {1, 0, 2, 3}, {0, 1, 2, 3}};
    /** Which corner of the face each of the four in the order below is. */
    private static final int[][] CORNER = {{0, 1, 2, 3}, {2, 3, 0, 1}, {3, 0, 1, 2}, {0, 1, 2, 3}, {3, 0, 1, 2}, {1, 2, 3, 0}};
    /** In that order: which two of the four directions each is at. */
    private static final int[] FIRST = {0, 0, 1, 1}, SECOND = {3, 2, 2, 3};

    /** How bright each side is in this world, and one that isn't shaded. */
    final float[] sides = new float[7];
    final float[] bright = new float[4];
    final int[] light = new int[4];
    private final float[] shades = new float[4];
    private final int[] lights = new int[4];
    /** What it was with the light beside the block, while that in front of it is worked out. */
    private final float[] wasBright = new float[4];
    private final int[] wasLight = new int[4];
    private final float[] beside = new float[4];

    /**
     * A face inside a block is lit by what's beside the block itself, so path next to a wall gets a shadow. How much of
     * that counts, and how much of what's in front of the block, is a setting.
     */
    void smooth(Around w, int at, BlockState state, Side f) {
        boolean out = f.edge || f.flat && state.isCollisionShapeFullBlock(w.region, w.pos(at));
        smooth(w, at, f, out);
        if (out) return;
        boolean path = BlockLight.needsState() && BlockLight.path(state);
        if (path && BlockLight.exactPaths()) return;
        boolean all = true;
        int axis = f.face < 2 ? 1 : f.face < 4 ? 2 : 0;
        for (int i = 0; i < 4; i++) {
            float v = Math.clamp(f.at[i * 3 + axis], 0, 1);
            all &= (beside[i] = BlockLight.beside((f.face & 1) == 1 ? 1 - v : v, path)) >= 1;
        }
        if (all) return;
        System.arraycopy(bright, 0, wasBright, 0, 4);
        System.arraycopy(light, 0, wasLight, 0, 4);
        smooth(w, at, f, true);
        for (int i = 0; i < 4; i++) {
            float k = beside[i];
            bright[i] = bright[i] * (1 - k) + wasBright[i] * k;
            light[i] = blend(light[i], wasLight[i], 0, 0, 1 - k, k, 0, 0);
        }
    }

    private void smooth(Around w, int at, Side f, boolean out) {
        int step = Around.STEP[f.face];
        int base = out ? at + step : at;
        int[] next = NEXT[f.face];
        int a0 = base + Around.STEP[next[0]], a1 = base + Around.STEP[next[1]], a2 = base + Around.STEP[next[2]], a3 = base + Around.STEP[next[3]];
        int l0 = w.light(a0), l1 = w.light(a1), l2 = w.light(a2), l3 = w.light(a3);
        float s0 = w.shade(a0), s1 = w.shade(a1), s2 = w.shade(a2), s3 = w.shade(a3);
        boolean c0 = w.clear(a0 + step), c1 = w.clear(a1 + step), c2 = w.clear(a2 + step), c3 = w.clear(a3 + step);
        // the block across each corner counts when there's a way to it
        int l03 = l0, l02 = l0, l12 = l0, l13 = l0;
        float s03 = s0, s02 = s0, s12 = s0, s13 = s0;
        if (c2 || c0) { int i = a0 + a2 - base; s02 = w.shade(i); l02 = w.light(i); }
        if (c3 || c0) { int i = a0 + a3 - base; s03 = w.shade(i); l03 = w.light(i); }
        if (c2 || c1) { int i = a1 + a2 - base; s12 = w.shade(i); l12 = w.light(i); }
        if (c3 || c1) { int i = a1 + a3 - base; s13 = w.shade(i); l13 = w.light(i); }
        int middle = w.light(out || (w.facts(at + step) & Facts.SOLID) == 0 ? at + step : at);
        float shade = w.shade(base);

        float[] s = shades;
        int[] l = lights;
        s[0] = (s3 + s0 + s03 + shade) * .25f;
        s[1] = (s2 + s0 + s02 + shade) * .25f;
        s[2] = (s2 + s1 + s12 + shade) * .25f;
        s[3] = (s3 + s1 + s13 + shade) * .25f;
        l[0] = blend(l3, l0, l03, middle);
        l[1] = blend(l2, l0, l02, middle);
        l[2] = blend(l2, l1, l12, middle);
        l[3] = blend(l3, l1, l13, middle);
        float side = sides[f.shade ? f.face : 6];
        int[] corner = CORNER[f.face];
        if (!f.partial) {
            for (int i = 0; i < 4; i++) {
                light[corner[i]] = l[i];
                bright[corner[i]] = s[i] * side;
            }
            return;
        }
        for (int i = 0; i < 4; i++) {
            float a = toward(f, next[0], next[FIRST[i]]), b = toward(f, next[3], next[SECOND[i]]);
            // how much of the light at each corner of the block's side this one gets
            float a1w = toward(f, next[1], next[FIRST[i]]), b1w = toward(f, next[2], next[SECOND[i]]);
            float w0 = a * b, w1 = a * b1w, w2 = a1w * b1w, w3 = a1w * b;
            float v = Math.clamp(s[0] * w0 + s[1] * w1 + s[2] * w2 + s[3] * w3, 0, 1);
            bright[corner[i]] = v * side;
            light[corner[i]] = blend(l[0], l[1], l[2], l[3], w0, w1, w2, w3);
        }
    }

    /** How far toward a direction the end of the face at another is, which is that one or the opposite. */
    private static float toward(Side f, int to, int at) { return (to & 1) == 1 ? f.ends[at] : 1 - f.ends[at]; }

    void start(BlockAndTintGetter world) {
        for (Direction d : Direction.values()) sides[d.ordinal()] = world.getShade(d, true);
        sides[6] = world.getShade(Direction.UP, false);
    }

    /** With light that's the same all over. */
    void plain(Side f, int packed) {
        float b = sides[f.shade ? f.face : 6];
        for (int i = 0; i < 4; i++) {
            bright[i] = b;
            light[i] = packed;
        }
    }

    /** The mean of four. Where it's all dark, as inside of blocks, the one in the middle counts for it. */
    private static int blend(int a, int b, int c, int middle) {
        if (a == 0) a = middle;
        if (b == 0) b = middle;
        if (c == 0) c = middle;
        return a + b + c + middle >> 2 & 0xFF00FF;
    }

    private static int blend(int a, int b, int c, int d, float wa, float wb, float wc, float wd) {
        int sky = (int) ((a >> 16 & 255) * wa + (b >> 16 & 255) * wb + (c >> 16 & 255) * wc + (d >> 16 & 255) * wd) & 255;
        int block = (int) ((a & 255) * wa + (b & 255) * wb + (c & 255) * wc + (d & 255) * wd) & 255;
        return sky << 16 | block;
    }
}
