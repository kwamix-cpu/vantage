package vantix.draw;

import com.mojang.blaze3d.buffers.GpuFence;
import com.mojang.blaze3d.systems.RenderSystem;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11;

/**
 * A mark in the graphics card's work that tells when it got there. The game sets one for each kind of memory it goes
 * round in, a dozen a picture, all at about the same place; here they are one, set when the picture is handed over.
 */
public final class OneFence implements GpuFence {
    private static @Nullable Mark next;

    private static final class Mark {
        private @Nullable GpuFence fence;
        private int holders;
        private boolean sent, reached;

        private void set() {
            if (fence == null && holders > 0) fence = RenderSystem.getDevice().createCommandEncoder().createFence();
        }
    }

    /** At the end of a picture. */
    public static void set() {
        if (next != null) next.set();
        next = null;
    }

    private @Nullable Mark mark;

    public OneFence() {
        if (next == null) next = new Mark();
        mark = next;
        mark.holders++;
    }

    @Override
    public boolean awaitCompletion(long time) {
        Mark on = mark;
        if (on == null || on.reached) return true;
        // Asked for before the picture ended, so the mark has to be set now, and what comes later gets another.
        if (on == next) set();
        if (!on.sent) {
            // A mark that was never sent off is never reached.
            if (RenderSystem.getDevice().getBackendName().equals("OpenGL")) GL11.glFlush();
            on.sent = true;
        }
        return on.reached = on.fence.awaitCompletion(time);
    }

    @Override
    public void close() {
        Mark on = mark;
        if (on == null) return;
        mark = null;
        if (--on.holders == 0 && on.fence != null) on.fence.close();
    }
}
