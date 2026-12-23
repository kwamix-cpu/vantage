package vantix.terrain;

import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

import java.util.Arrays;
import java.util.function.Predicate;

/**
 * Finds the sections that can be seen from the camera. What's seen is always on a straight line from it, so the search
 * only ever goes outwards, stays on the screen, and through each side of a section only sees on through the part of
 * the screen it was itself seen in. The game's own search does none of that, so its list has more that's hidden.
 * That's a lot in caves. Under the open sky it's next to nothing and there's far more to search, so it's given up there.
 */
public final class Look {
    private static final Direction[] ALL = Direction.values();
    /** After how many sections it's taken to be out in the open, and for how many frames that's then believed, at most. */
    private static final int MOST = 400, REST = 64;
    private static final float[] WHOLE = {-Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
    /** The search each section was last found in, or minus that when it was found to be off the screen. */
    private int[] found = new int[0];
    /** The part of the screen each is seen in through the side it's entered by: left, bottom, right and top for each axis. */
    private float[] parts = new float[0];
    /** The axes each was entered along. */
    private byte[] ways = new byte[0];
    private RenderSection[] todo = new RenderSection[0];
    private int search, rest, nap = 4;
    private boolean all = true;
    private float rx, ry, rz, ux, uy, uz, fx, fy, fz;
    private float left, bottom, right, top;

    /** Whether it was found by the last search. */
    public boolean sees(RenderSection section) {
        return all || section.index < found.length && found[section.index] == search;
    }

    /** Searches, or takes everything as seen when walls aren't to hide things or the camera is above or below the world. */
    public void search(ViewArea area, Vec3 eye, Matrix4fc view, boolean walls, Predicate<BlockPos> near) {
        int cx = SectionPos.blockToSectionCoord(eye.x), cy = SectionPos.blockToSectionCoord(eye.y), cz = SectionPos.blockToSectionCoord(eye.z);
        RenderSection start = walls && area != null ? area.getRenderSection(SectionPos.asLong(cx, cy, cz)) : null;
        all = start == null || rest > 0;
        if (rest > 0) rest--;
        if (all) return;
        rx = view.m00(); ry = view.m10(); rz = view.m20();
        ux = view.m01(); uy = view.m11(); uz = view.m21();
        fx = -view.m02(); fy = -view.m12(); fz = -view.m22();
        search++;
        room(start.index);
        found[start.index] = search;
        int from = 0, to = 0;
        todo[to++] = start;
        while (from < to) {
            if (from == MOST) {
                all = true;
                rest = nap = Math.min(REST, nap * 2);
                break;
            }
            RenderSection at = todo[from++];
            BlockPos corner = at.getRenderOrigin();
            int sx = corner.getX() >> 4, sy = corner.getY() >> 4, sz = corner.getZ() >> 4;
            SectionMesh mesh = at.getSectionMesh();
            for (int d = 0; d < 6; d++) {
                Direction side = ALL[d];
                int dx = side.getStepX(), dy = side.getStepY(), dz = side.getStepZ();
                if ((sx - cx) * dx + (sy - cy) * dy + (sz - cz) * dz < 0) continue;
                if (at == start) set(WHOLE, 0);
                else if (!through(at, mesh, side, sx - cx, sy - cy, sz - cz)) continue;
                RenderSection next = area.getRenderSection(SectionPos.asLong(sx + dx, sy + dy, sz + dz));
                if (next == null) continue;
                int i = next.index;
                room(i);
                if (found[i] == -search) continue;
                if (!cut(corner.getX() - eye.x, corner.getY() - eye.y, corner.getZ() - eye.z, side)) continue;
                if (found[i] != search) {
                    if (!near.test(next.getRenderOrigin())) {
                        found[i] = -search;
                        continue;
                    }
                    found[i] = search;
                    ways[i] = 0;
                    if (to == todo.length) todo = Arrays.copyOf(todo, to * 2);
                    todo[to++] = next;
                }
                int axis = side.getAxis().ordinal(), p = i * 12 + axis * 4;
                ways[i] |= (byte) (1 << axis);
                parts[p] = left;
                parts[p + 1] = bottom;
                parts[p + 2] = right;
                parts[p + 3] = top;
            }
        }
        if (!all) nap = 4;
        Arrays.fill(todo, 0, to, null);
    }

    private void room(int i) {
        if (i < found.length) return;
        int size = Math.max(i + 1, Math.max(4096, found.length * 2));
        found = Arrays.copyOf(found, size);
        parts = Arrays.copyOf(parts, size * 12);
        ways = Arrays.copyOf(ways, size);
        if (todo.length == 0) todo = new RenderSection[1024];
    }

    /** Sets the part of the screen to what a side can be seen through from all the sides the section was entered by. */
    private boolean through(RenderSection at, SectionMesh mesh, Direction side, int x, int y, int z) {
        int way = ways[at.index];
        boolean open = mesh == CompiledSectionMesh.UNCOMPILED, any = false;
        for (int axis = 0; axis < 3; axis++) {
            if ((way >> axis & 1) == 0) continue;
            // the side it was entered by is the one toward the camera
            Direction in = switch (axis) {
                case 0 -> x > 0 ? Direction.WEST : Direction.EAST;
                case 1 -> y > 0 ? Direction.DOWN : Direction.UP;
                default -> z > 0 ? Direction.NORTH : Direction.SOUTH;
            };
            if (!open && !mesh.facesCanSeeEachother(in, side)) continue;
            int p = at.index * 12 + axis * 4;
            if (!any) set(parts, p);
            else {
                left = Math.min(left, parts[p]);
                bottom = Math.min(bottom, parts[p + 1]);
                right = Math.max(right, parts[p + 2]);
                top = Math.max(top, parts[p + 3]);
            }
            any = true;
        }
        return any;
    }

    private void set(float[] from, int p) {
        left = from[p];
        bottom = from[p + 1];
        right = from[p + 2];
        top = from[p + 3];
    }

    /**
     * Cuts the part of the screen down to where a side of the section at that corner is, and a block around it because
     * models may stick out. False when nothing is left.
     */
    private boolean cut(double x, double y, double z, Direction side) {
        Direction.Axis axis = side.getAxis();
        int out = side.getStepX() + side.getStepY() + side.getStepZ() > 0 ? 16 : 0;
        float l = Float.MAX_VALUE, b = Float.MAX_VALUE, r = -Float.MAX_VALUE, t = -Float.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            int one = (i & 1) == 0 ? -1 : 17, two = (i & 2) == 0 ? -1 : 17;
            float px = (float) x + (axis == Direction.Axis.X ? out : one);
            float py = (float) y + (axis == Direction.Axis.Y ? out : axis == Direction.Axis.X ? one : two);
            float pz = (float) z + (axis == Direction.Axis.Z ? out : two);
            float far = px * fx + py * fy + pz * fz;
            // beside or behind the camera, where it has no place on the screen
            if (far < 0.1f) return true;
            float across = (px * rx + py * ry + pz * rz) / far, up = (px * ux + py * uy + pz * uz) / far;
            l = Math.min(l, across);
            r = Math.max(r, across);
            b = Math.min(b, up);
            t = Math.max(t, up);
        }
        left = Math.max(left, l);
        right = Math.min(right, r);
        bottom = Math.max(bottom, b);
        top = Math.min(top, t);
        return left < right && bottom < top;
    }
}
