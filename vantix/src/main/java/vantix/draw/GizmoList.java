package vantix.draw;

/** Where debug shapes of the render thread are collected. The game looks it up per thread for every shape; the render thread has a field. */
public final class GizmoList {
    public static Object now;

    private GizmoList() {}
}
