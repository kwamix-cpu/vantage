package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.CommandEncoder;
import net.minecraft.client.renderer.DynamicUniformStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Small;

/** See {@link Small}. */
@Mixin(DynamicUniformStorage.class)
public abstract class SmallWriteMixin {
    @WrapOperation(method = {"writeUniform", "writeUniforms"}, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;mapBuffer(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;ZZ)Lcom/mojang/blaze3d/buffers/GpuBuffer$MappedView;"))
    private GpuBuffer.MappedView vantix$open(CommandEncoder by, GpuBufferSlice into, boolean read, boolean write, Operation<GpuBuffer.MappedView> open) {
        GpuBuffer.MappedView small = Small.write(into);
        return small != null ? small : open.call(by, into, read, write);
    }
}
