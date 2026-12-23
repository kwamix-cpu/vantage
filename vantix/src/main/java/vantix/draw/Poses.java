package vantix.draw;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;

/** Where each mob part stands, written over the ones of the last frame instead of into new ones. */
public final class Poses {
    private static final int MOST = 16384;
    /** Frames after which the ones that weren't needed are let go. */
    private static final int LOOK = 600;

    private static PoseStack.Pose[] poses = new PoseStack.Pose[256];
    private static int next, busiest, frames;

    private Poses() {}

    public static PoseStack.Pose copy(PoseStack.Pose from) {
        if (next == MOST || !RenderSystem.isOnRenderThread()) return from.copy();
        if (next == poses.length) poses = Arrays.copyOf(poses, next * 2);
        PoseStack.Pose p = poses[next];
        if (p == null) p = poses[next] = from.copy();
        else p.set(from);
        next++;
        return p;
    }

    /** A new frame: everything handed out before has been drawn. */
    public static void frame() {
        busiest = Math.max(busiest, next);
        next = 0;
        if (++frames < LOOK) return;
        frames = 0;
        int keep = Math.max(256, Integer.highestOneBit(Math.max(1, busiest - 1)) * 2);
        if (keep < poses.length) poses = Arrays.copyOf(poses, keep);
        busiest = 0;
    }
}
