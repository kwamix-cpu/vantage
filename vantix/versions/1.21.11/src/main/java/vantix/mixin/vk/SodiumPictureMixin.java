package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderTextureSlot;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.DefaultShaderInterface;
import org.spongepowered.asm.mixin.Mixin;
import vantix.vulkan.Gpu;
import vantix.vulkan.SodiumProgram;

/** The pictures of the blocks and of the light, for Sodium's shaders. */
@Mixin(value = DefaultShaderInterface.class, remap = false)
public abstract class SodiumPictureMixin {
    @WrapMethod(method = "bindTexture")
    private void vantix$picture(ChunkShaderTextureSlot slot, GpuTextureView picture, GpuSampler look, Operation<Void> original) {
        if (Gpu.now() == null) original.call(slot, picture, look);
        else SodiumProgram.picture(slot, picture, look);
    }
}
