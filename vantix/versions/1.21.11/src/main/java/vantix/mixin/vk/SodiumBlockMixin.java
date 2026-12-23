package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBuffer;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformBlock;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.vulkan.Gpu;
import vantix.vulkan.SodiumProgram;

/** Whole buffers for Sodium's shaders. */
@Mixin(value = GlUniformBlock.class, remap = false)
public abstract class SodiumBlockMixin {
    @Shadow @Final private int binding;

    @WrapMethod(method = "bindBuffer")
    private void vantix$block(GlBuffer data, Operation<Void> original) {
        if (Gpu.now() == null) original.call(data);
        else SodiumProgram.block(binding, data);
    }
}
