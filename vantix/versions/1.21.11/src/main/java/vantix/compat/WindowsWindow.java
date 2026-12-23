package vantix.compat;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.system.Platform;
import org.lwjgl.system.windows.User32;

/** What Windows itself says about the game's window. The game hears of it only when it next asks for what happened. */
public final class WindowsWindow {
    private WindowsWindow() {}

    private static final boolean WINDOWS = Platform.get() == Platform.WINDOWS;
    private static long known, handle;

    private static long find(long window) {
        return GLFWNativeWin32.glfwGetWin32Window(window);
    }

    public static boolean minimized() {
        if (!WINDOWS) return false;
        long window = Minecraft.getInstance().getWindow().handle();
        if (window != known) {
            handle = find(window);
            known = window;
        }
        return handle != 0 && User32.IsIconic(handle);
    }
}
