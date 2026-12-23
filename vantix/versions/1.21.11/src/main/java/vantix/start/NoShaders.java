package vantix.start;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The shaders of Iris are made for OpenGL. Whoever wants some is told, and can go back to that. */
public final class NoShaders {
    private NoShaders() {}

    public static Screen screen(@Nullable Screen before) {
        Minecraft mc = Minecraft.getInstance();
        return new ConfirmScreen(yes -> {
            if (yes) Ask.OPTION.set("opengl");
            mc.setScreen(before);
        }, Component.literal("Shaders need OpenGL"), Component.literal("The game uses Vulkan now, and shaders don't work with it on this version.\n\nDo you want OpenGL back? It's used from the next start of the game on, and you can switch anytime in Video Settings."),
                Component.literal("Use OpenGL"), CommonComponents.GUI_BACK);
    }
}
