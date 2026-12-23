package vantix.perf;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import vantix.compat.GameWindow;
import vantix.compat.Resolutions;

import java.util.Set;

/**
 * One fullscreen setting on every Minecraft version: off, borderless (the game fills the screen, and other windows can go
 * over it) or exclusive (the game has the screen to itself). F11 uses the one picked last. Minecraft has both kinds since
 * 26.2, where changing between them needed a restart; for older ones {@link GameWindow} makes the borderless window.
 */
public final class Fullscreen {
    private static final String[] NAMES = {"Off", "Borderless", "Exclusive"};

    /** The names of the settings this one takes the place of. */
    private static final Set<String> REPLACED = Set.of("options.fullscreen", "options.exclusiveFullscreen", "sodium.options.fullscreen_mode.name");

    private Fullscreen() {}

    /** A mod of the player's own that adds another borderless setting: Vantix leaves the window to it. */
    public static final boolean HANDLED_ELSEWHERE = FabricLoader.getInstance().isModLoaded("cwb");

    static boolean replaces(Component name) {
        return !HANDLED_ELSEWHERE && name.getContents() instanceof TranslatableContents t && REPLACED.contains(t.getKey());
    }

    private static int now() {
        if (!Minecraft.getInstance().options.fullscreen().get()) return 0;
        return GameWindow.borderless() ? 1 : 2;
    }

    public static VideoOptions.Setting setting() {
        return new VideoOptions.Choice("Fullscreen", "Borderless fills the screen and lets other windows go over the game, so switching to them is instant. "
                + "Exclusive gives the game the screen to itself. F11 uses the one you picked last", Fullscreen::text, by -> set(Math.floorMod(now() + by, NAMES.length)));
    }

    private static String text() {
        int now = now();
        return now == 2 && GameWindow.needsRestart() ? "After a restart" : NAMES[now];
    }

    /** The resolution only counts for exclusive fullscreen, or when another mod does it. */
    static boolean resolutionCounts() { return Resolutions.count() > 0 && (HANDLED_ELSEWHERE || now() != 1); }

    /** The same for a setting of Sodium's. */
    static boolean pointless(Component name) {
        return !HANDLED_ELSEWHERE && now() == 1 && name.getContents() instanceof TranslatableContents t && t.getKey().equals("options.fullscreen.resolution");
    }

    private static void set(int mode) {
        var o = Minecraft.getInstance().options;
        if (mode != 0) GameWindow.borderless(mode == 1);
        o.fullscreen().set(mode != 0);
        o.save();
    }

    /** Whether the game pauses when you go to another window, which it otherwise only lets you change with F3 + P. */
    public static VideoOptions.Setting pause() {
        var o = Minecraft.getInstance().options;
        return new VideoOptions.Choice("Pause when you leave", "Open the game menu when you switch to another window",
                () -> o.pauseOnLostFocus ? "On" : "Off", by -> { o.pauseOnLostFocus = !o.pauseOnLostFocus; o.save(); });
    }
}
