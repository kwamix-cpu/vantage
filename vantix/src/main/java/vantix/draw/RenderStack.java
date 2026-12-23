package vantix.draw;

import org.lwjgl.system.MemoryStack;

/** The render thread's own scratch memory for calls to the graphics card, kept in a field: it's asked for many times for every draw. */
public final class RenderStack {
    private static Thread thread;
    private static MemoryStack stack;

    private RenderStack() {}

    /** Called once, from the render thread. */
    public static void keep(MemoryStack own) {
        if (thread != null) return;
        stack = own;
        thread = Thread.currentThread();
    }

    /** The render thread's stack if this is that thread, otherwise null. */
    public static MemoryStack mine() { return Thread.currentThread() == thread ? stack : null; }
}
