package vantix.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Game calls whose names differ between Minecraft versions. */
public final class Mc {
    /** The part of a blended biome colour that says how see-through it is. */
    public static final int BLEND_ALPHA = 0xFF000000;

    /** Whether the game itself moves a mob's box to where it's drawn before asking if it's in view. */
    public static final boolean BOXES_FOLLOW = false;

    /** The call that asks for a mob's box, written out in full because the finished 1.21.11 jar has other names. */
    public static final String BOX_CALL = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getBoundingBoxForCulling(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/AABB;";

    /** Whether this version of the game shares no memory with NVIDIA cards by itself. */
    public static final boolean NVIDIA_CHOICE = false;

    private Mc() {}

    public static net.minecraft.resources.Identifier id(String path) { return net.minecraft.resources.Identifier.fromNamespaceAndPath("vantix", path); }

    public static Screen screen() { return Minecraft.getInstance().gui.screen(); }

    public static void setScreen(Screen s) { Minecraft.getInstance().gui.setScreen(s); }

    public static void reloadChunks() { var x = Minecraft.getInstance().levelExtractor; if (x != null) x.allChanged(); }

    public static net.minecraft.world.phys.Vec3 cameraPos() { return Minecraft.getInstance().gameRenderer.mainCamera().position(); }

    public static int fps() { return Minecraft.getInstance().getFps(); }

    public static boolean windowMinimized() { return Minecraft.getInstance().getWindow().isMinimized(); }

    public static void endLoading(net.minecraft.client.gui.screens.Overlay loading) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.overlay() == loading) mc.gui.setOverlay(null);
    }

    /** Whether a mouse button is held right now, by its number in the key settings. */
    public static boolean held(int button) { return org.lwjgl.glfw.GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().handle(), button) == 1; }

    /** Whether the loading screen is up. */
    public static boolean loading() { return Minecraft.getInstance().gui.overlay() != null; }

    /** Says something in the corner of the screen. */
    public static void tell(String title, String text) {
        net.minecraft.client.gui.components.toasts.SystemToast.add(Minecraft.getInstance().gui.toastManager(), new net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId(10_000),
                net.minecraft.network.chat.Component.literal(title), net.minecraft.network.chat.Component.literal(text));
    }

    /** The setting for exclusive fullscreen, on versions that have one. */
    public static net.minecraft.client.@org.jspecify.annotations.Nullable OptionInstance<Boolean> exclusive(net.minecraft.client.Options options) { return options.exclusiveFullscreen(); }
}
