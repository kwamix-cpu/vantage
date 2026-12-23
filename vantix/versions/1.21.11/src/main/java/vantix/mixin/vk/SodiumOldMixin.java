package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.gl.device.RenderDevice;
import net.caffeinemc.mods.sodium.client.gl.functions.BufferStorageFunctions;
import org.spongepowered.asm.mixin.Mixin;
import vantix.vulkan.Gpu;

/** Without the newest parts of OpenGL Sodium asks for less, and that's all there with Vulkan. */
@Mixin(value = BufferStorageFunctions.class, remap = false)
public abstract class SodiumOldMixin {
    @WrapMethod(method = "pickBest")
    private static BufferStorageFunctions vantix$old(RenderDevice device, Operation<BufferStorageFunctions> original) { return Gpu.now() == null ? original.call(device) : BufferStorageFunctions.NONE; }
}
