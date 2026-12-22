package vantix.compat;

import net.minecraft.client.Minecraft;

/** Which kind of fullscreen the game uses. This version has both kinds, and changes between them while it runs. */
public final class GameWindow {
    private GameWindow() {}

    public static boolean borderless() { return !Minecraft.getInstance().options.exclusiveFullscreen().get(); }

    public static void borderless(boolean on) { Minecraft.getInstance().options.exclusiveFullscreen().set(!on); }

    /** The kind picked always counts straight away here. */
    public static boolean needsRestart() { return false; }
}
