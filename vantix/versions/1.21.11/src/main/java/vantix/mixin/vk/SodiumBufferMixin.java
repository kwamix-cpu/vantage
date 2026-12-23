package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBuffer;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBuffer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vulkan.Gpu;
import vantix.vulkan.SodiumList;

/** Sodium's buffers, with memory of ours. */
@Mixin(value = GlBuffer.class, remap = false)
public abstract class SodiumBufferMixin implements SodiumList.Has {
    @Unique private @Nullable GpuBuffer vantix$is;

    @Override public @Nullable GpuBuffer vantix$buffer() { return vantix$is; }

    @Override public void vantix$buffer(@Nullable GpuBuffer is) { vantix$is = is; }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL20C;glGenBuffers()I"))
    private static int vantix$none(Operation<Integer> original) { return Gpu.now() == null ? original.call() : 0; }
}
