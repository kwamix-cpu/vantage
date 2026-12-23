package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.caffeinemc.mods.sodium.client.gl.device.GLRenderDevice;
import org.spongepowered.asm.mixin.Mixin;
import vantix.vulkan.Gpu;
import vantix.vulkan.SodiumList;

/** Everything Sodium asks of the graphics card goes through this. */
@Mixin(value = GLRenderDevice.class, remap = false)
public abstract class SodiumListMixin {
    @WrapMethod(method = "createCommandList")
    private CommandList vantix$list(Operation<CommandList> original) { return Gpu.now() == null ? original.call() : SodiumList.ONE; }
}
