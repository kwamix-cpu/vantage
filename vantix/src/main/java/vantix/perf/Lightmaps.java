package vantix.perf;

import org.joml.Vector3fc;

/** The light texture is drawn again every tick, mostly for a flicker too small to see. This remembers what it was last drawn with. */
public final class Lightmaps {
    /** Half of the smallest step a colour can take on screen; the flicker of torches may go a little further. */
    private static final float STEP = 0.002F, FLICKER = 0.008F;

    private final float[] last = new float[24], now = new float[24];
    private int n;
    private boolean drawn;

    public Lightmaps add(float v) {
        now[n++] = v;
        return this;
    }

    public Lightmaps add(Vector3fc v) { return add(v.x()).add(v.y()).add(v.z()); }

    /** Whether it would look the same as last time. The first value is the torches' light. */
    public boolean same() {
        boolean same = drawn;
        for (int i = 0; same && i < n; i++) same = Math.abs(now[i] - last[i]) <= (i == 0 ? FLICKER : STEP);
        if (!same) System.arraycopy(now, 0, last, 0, n);
        drawn = true;
        n = 0;
        return same;
    }
}
