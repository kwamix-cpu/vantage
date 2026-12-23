package vantix.start;

/** For Iris: back to OpenGL from the next start on, picked by the player who wants shaders. */
public final class ToOpenGl implements Runnable {
    @Override public void run() { Ask.OPTION.set("opengl"); }
}
