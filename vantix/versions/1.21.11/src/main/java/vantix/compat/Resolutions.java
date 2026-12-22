package vantix.compat;

import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** The resolutions the screen can do. */
public final class Resolutions {
    private Resolutions() {}

    private static @Nullable Monitor monitor() { return Minecraft.getInstance().getWindow().findBestMonitor(); }

    public static int count() {
        Monitor m = monitor();
        return m == null ? 0 : m.getModeCount();
    }

    /** -1 for the one the screen has anyway. */
    public static int now() {
        Monitor m = monitor();
        return m == null ? -1 : Minecraft.getInstance().getWindow().getPreferredFullscreenVideoMode().map(m::getVideoModeIndex).orElse(-1);
    }

    public static String text(int number) {
        VideoMode v = monitor().getMode(number);
        return v.getWidth() + "x" + v.getHeight() + " at " + v.getRefreshRate() + " Hz";
    }

    public static void use(int number) {
        Monitor m = monitor();
        if (m == null) return;
        var window = Minecraft.getInstance().getWindow();
        window.setPreferredFullscreenVideoMode(number < 0 ? Optional.empty() : Optional.of(m.getMode(number)));
        window.changeFullscreenVideoMode();
    }
}
