package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.opengl.BufferStorage;
import com.mojang.blaze3d.opengl.DirectStateAccess;
import com.mojang.blaze3d.opengl.GlBuffer;
import com.mojang.blaze3d.opengl.GlCommandEncoder;
import com.mojang.blaze3d.opengl.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.OnDirectX;

/** See {@link OnDirectX}. */
@Mixin(GlCommandEncoder.class)
public abstract class NoRushMixin {
    @WrapOperation(method = "mapBuffer(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;ZZ)Lcom/mojang/blaze3d/buffers/GpuBuffer$MappedView;", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/opengl/BufferStorage;mapBuffer(Lcom/mojang/blaze3d/opengl/DirectStateAccess;Lcom/mojang/blaze3d/opengl/GlBuffer;JJI)Lcom/mojang/blaze3d/opengl/GlBuffer$GlMappedView;"))
    private GlBuffer.GlMappedView vantix$wait(BufferStorage storage, DirectStateAccess access, GlBuffer buffer, long from, long length, int flags, Operation<GlBuffer.GlMappedView> map) {
        return map.call(storage, access, buffer, from, length, OnDirectX.is(() -> GlStateManager._getString(7937)) ? flags & ~32 : flags);
    }
}
