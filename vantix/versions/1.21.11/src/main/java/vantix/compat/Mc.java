package vantix.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Game calls whose names differ between Minecraft versions. */
public final class Mc {
    /** The part of a blended biome colour that says how see-through it is. */
    public static final int BLEND_ALPHA = 0;

    private Mc() {}

    public static net.minecraft.resources.Identifier id(String path) { return net.minecraft.resources.Identifier.fromNamespaceAndPath("vantix", path); }

    public static Screen screen() { return Minecraft.getInstance().screen; }

    public static void setScreen(Screen s) { Minecraft.getInstance().setScreen(s); }

    public static void reloadChunks() { var x = Minecraft.getInstance().levelRenderer; if (x != null) x.allChanged(); }

    public static net.minecraft.world.phys.Vec3 cameraPos() { return Minecraft.getInstance().gameRenderer.getMainCamera().position(); }

    public static int fps() { return Minecraft.getInstance().getFps(); }

    public static boolean windowMinimized() { return Minecraft.getInstance().getWindow().isMinimized(); }

    public static void endLoading(net.minecraft.client.gui.screens.Overlay loading) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() == loading) mc.setOverlay(null);
    }
}
