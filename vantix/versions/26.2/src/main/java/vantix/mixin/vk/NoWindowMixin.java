package vantix.mixin.vk;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Mods ask for the keys of the window OpenGL draws to. With Vulkan that's none, and the game would crash. */
@Mixin(value = GLFW.class, remap = false)
public abstract class NoWindowMixin {
    @ModifyVariable(method = {"glfwGetKey", "glfwGetMouseButton"}, at = @At("HEAD"), argsOnly = true)
    private static long vantix$window(long window) { return window != 0 ? window : vantix$game(); }

    @Unique private static long vantix$game() {
        Minecraft mc = Minecraft.getInstance();
        return mc == null || mc.getWindow() == null ? 0 : mc.getWindow().handle();
    }
}
