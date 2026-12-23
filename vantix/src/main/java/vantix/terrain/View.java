package vantix.terrain;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import org.joml.Matrix4f;

/** The four sides of the screen as planes through the camera, to tell quickly which sections are on it. */
final class View {
    /** Half of a section and the block its models may stick out. */
    private static final float HALF = 9;
    private final Matrix4f last = new Matrix4f();
    private final float[] planes = new float[16];
    private double x, y, z;
    private boolean any;

    /** Takes over what the game's own has. False when that's what it was before too. */
    boolean set(Frustum from) {
        if (any && from.camX == x && from.camY == y && from.camZ == z && from.matrix.equals(last)) return false;
        any = true;
        x = from.camX;
        y = from.camY;
        z = from.camZ;
        Matrix4f m = last.set(from.matrix);
        plane(0, m.m03() + m.m00(), m.m13() + m.m10(), m.m23() + m.m20(), m.m33() + m.m30());
        plane(4, m.m03() - m.m00(), m.m13() - m.m10(), m.m23() - m.m20(), m.m33() - m.m30());
        plane(8, m.m03() + m.m01(), m.m13() + m.m11(), m.m23() + m.m21(), m.m33() + m.m31());
        plane(12, m.m03() - m.m01(), m.m13() - m.m11(), m.m23() - m.m21(), m.m33() - m.m31());
        return true;
    }

    /** The last is how far the middle of a section may be outside with a corner of it still in. */
    private void plane(int at, float a, float b, float c, float d) {
        planes[at] = a;
        planes[at + 1] = b;
        planes[at + 2] = c;
        planes[at + 3] = d + HALF * (Math.abs(a) + Math.abs(b) + Math.abs(c));
    }

    boolean sees(BlockPos corner) {
        float mx = (float) (corner.getX() + 8 - x), my = (float) (corner.getY() + 8 - y), mz = (float) (corner.getZ() + 8 - z);
        float[] p = planes;
        return p[0] * mx + p[1] * my + p[2] * mz + p[3] >= 0 && p[4] * mx + p[5] * my + p[6] * mz + p[7] >= 0
                && p[8] * mx + p[9] * my + p[10] * mz + p[11] >= 0 && p[12] * mx + p[13] * my + p[14] * mz + p[15] >= 0;
    }
}
