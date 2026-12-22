package vantix.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/** Which kind of fullscreen the game uses. This version has both kinds, but picks one when it starts. Vantix makes the borderless
 * window itself when the game started with the other kind, so changing it counts straight away. */
public final class GameWindow {
    public static final boolean WINDOWS = Util.getPlatform() == Util.OS.WINDOWS;

    private GameWindow() {}

    /** The window, asked to go fullscreen again after its kind changed. */
    public interface Again {
        void vantix$again();
    }

    /** The kind the game started with. */
    private static Boolean startedExclusive;

    private static boolean exclusive() { return Minecraft.getInstance().options.exclusiveFullscreen().get(); }

    public static boolean borderless() {
        if (startedExclusive == null) startedExclusive = exclusive();
        return !exclusive();
    }

    public static void borderless(boolean on) {
        if (borderless() == on) return;
        Minecraft.getInstance().options.exclusiveFullscreen().set(!on);
        again();
    }

    /** Whether Vantix makes the fullscreen window. */
    public static boolean makes() {
        return borderless() && startedExclusive && can();
    }

    /** Exclusive was picked, but the window the game made when it started can only be borderless. */
    public static boolean needsRestart() { return WINDOWS && Boolean.FALSE.equals(startedExclusive) && exclusive(); }

    private static void again() {
        var window = Minecraft.getInstance().getWindow();
        if (window != null && window.isFullscreen()) ((Again) (Object) window).vantix$again();
    }

    /** On macOS and Wayland a window can't cover the screen by itself, and the game's own fullscreen is as good as borderless there. */
    private static boolean can() {
        int platform = GLFW.glfwGetPlatform();
        return platform == GLFW.GLFW_PLATFORM_WIN32 || platform == GLFW.GLFW_PLATFORM_X11;
    }
}
