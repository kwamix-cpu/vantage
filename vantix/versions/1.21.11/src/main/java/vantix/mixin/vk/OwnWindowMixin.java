package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.start.Ask;
import vantix.start.Graphics;
import vantix.vulkan.Gpu;

/** A window for our own Vulkan. See {@link Gpu}. */
@Mixin(Window.class)
public abstract class OwnWindowMixin {
    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false))
    private void vantix$plain(CallbackInfo ci) {
        if (Graphics.ours() && Ask.open()) GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_NO_API);
    }

    @WrapWithCondition(method = "updateVsync", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapInterval(I)V", remap = false))
    private boolean vantix$vsync(int every) {
        Gpu gpu = Gpu.now();
        if (gpu != null) gpu.vsync(every != 0);
        return gpu == null;
    }
}
