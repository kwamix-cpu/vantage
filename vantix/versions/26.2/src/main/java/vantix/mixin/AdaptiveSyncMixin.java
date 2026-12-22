package vantix.mixin;

import com.mojang.blaze3d.opengl.GlSurface;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vantix.config.Looks;

/** A swap interval of -1 is VSync that lets a late frame through, on drivers that have it. */
@Mixin(GlSurface.class)
public abstract class AdaptiveSyncMixin {
    @ModifyArg(method = "configure", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapInterval(I)V"))
    private int vantix$late(int interval) {
        return interval == 1 && Looks.Screen.ADAPTIVE.on() && (GLFW.glfwExtensionSupported("GLX_EXT_swap_control_tear")
                || GLFW.glfwExtensionSupported("WGL_EXT_swap_control_tear")) ? -1 : interval;
    }
}
