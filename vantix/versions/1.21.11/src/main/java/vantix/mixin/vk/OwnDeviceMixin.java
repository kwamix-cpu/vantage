package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.SamplerCache;
import net.minecraft.client.renderer.DynamicUniforms;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.Fitting;
import vantix.vulkan.Gpu;

/** Our own Vulkan in place of the game's OpenGL. See {@link Gpu}. */
@Mixin(RenderSystem.class)
public abstract class OwnDeviceMixin {
    @Shadow private static @Nullable GpuDevice DEVICE;
    @Shadow private static String apiDescription;
    @Shadow private static @Nullable DynamicUniforms dynamicUniforms;
    @Shadow private static SamplerCache samplerCache;

    @WrapMethod(method = "initRenderer")
    private static void vantix$start(long window, int level, boolean now, ShaderSource shaders, boolean labels, Operation<Void> plain) {
        // mostly it's only the making of OpenGL that's something else, so that whatever other mods do here still happens
        if (!Gpu.chosen() || Fitting.placed) {
            plain.call(window, level, now, shaders, labels);
            return;
        }
        DEVICE = Gpu.start(window, shaders);
        apiDescription = DEVICE.getImplementationInformation();
        dynamicUniforms = new DynamicUniforms();
        samplerCache.initialize();
    }

    @WrapWithCondition(method = "flipFrame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V", remap = false))
    private static boolean vantix$flip(long window) {
        Gpu gpu = Gpu.now();
        if (gpu != null) gpu.flip();
        return gpu == null;
    }

    /** A key may have the game draw a frame in the middle of this one, which would take the picture this one is drawn to. */
    @WrapWithCondition(method = "flipFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;pollEvents()V", ordinal = 0))
    private static boolean vantix$later() { return Gpu.now() == null; }
}
