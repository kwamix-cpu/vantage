package vantix.draw;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * Lines of debug shapes, of which there can be tens of thousands. The game turns both ends of each line into the view to
 * see if one of them is behind you. Only how far in front of you they are is needed for that.
 */
public final class Thin {
    private Thin() {}

    private static final Matrix4f STILL = new Matrix4f();
    /** Where the game cuts lines off, and how close to it a line is left to the game. */
    private static final float CUT = -0.05F, CLOSE = 0.01F;

    public static boolean still(PoseStack.Pose pose) { return STILL.equals(pose.pose()); }

    /** Draws a line, or leaves it out when it is behind you. False when the game has to cut it. */
    public static boolean line(VertexConsumer to, Matrix4fc view, Vec3 eye, Vec3 start, Vec3 end, int color, float width) {
        float ax = (float) (start.x() - eye.x()), ay = (float) (start.y() - eye.y()), az = (float) (start.z() - eye.z());
        float bx = (float) (end.x() - eye.x()), by = (float) (end.y() - eye.y()), bz = (float) (end.z() - eye.z());
        float a = view.m02() * ax + view.m12() * ay + view.m22() * az + view.m32(), b = view.m02() * bx + view.m12() * by + view.m22() * bz + view.m32();
        if (a > CUT + CLOSE && b > CUT + CLOSE) return true;
        // also false for numbers that aren't numbers
        if (!(a < CUT - CLOSE && b < CUT - CLOSE) || !(Math.abs(ax) + Math.abs(ay) + Math.abs(bx) + Math.abs(by) < 1e30F)) return false;
        float x = bx - ax, y = by - ay, z = bz - az;
        to.addVertex(ax, ay, az).setNormal(x, y, z).setColor(color).setLineWidth(width);
        to.addVertex(bx, by, bz).setNormal(x, y, z).setColor(color).setLineWidth(width);
        return true;
    }
}
