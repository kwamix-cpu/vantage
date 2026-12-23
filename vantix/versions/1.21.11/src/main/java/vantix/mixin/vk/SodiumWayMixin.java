package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.gl.arena.staging.StagingBuffer;
import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegionManager;
import org.spongepowered.asm.mixin.Mixin;
import vantix.vulkan.Gpu;
import vantix.vulkan.SodiumList;

/** How the world gets to the graphics card. */
@Mixin(value = RenderRegionManager.class, remap = false)
public abstract class SodiumWayMixin {
    @WrapMethod(method = "createStagingBuffer")
    private static StagingBuffer vantix$way(CommandList list, Operation<StagingBuffer> original) { return Gpu.now() == null ? original.call(list) : new SodiumList.Way(); }
}
