package vantix.compat;

import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.Platform;
import org.lwjgl.system.windows.User32;

/** What Windows itself says about the game's window. The game hears of it only when it next asks for what happened. */
public final class WindowsWindow {
    private WindowsWindow() {}

    private static final boolean WINDOWS = Platform.get() == Platform.WINDOWS;
    private static long known, handle;

    private static long find(long window) {
        int about = SDLVideo.SDL_GetWindowProperties(window);
        return about == 0 ? 0 : SDLProperties.SDL_GetPointerProperty(about, SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0);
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
