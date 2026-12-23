package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.DynamicUniformStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Small;

/** See {@link Small}. */
@Mixin(DynamicUniformStorage.class)
public abstract class SmallWriteMixin {
    @WrapOperation(method = {"writeUniform", "writeUniforms"}, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/GpuBufferSlice;map(ZZ)Lcom/mojang/blaze3d/buffers/GpuBufferSlice$MappedView;"))
    private GpuBufferSlice.MappedView vantix$open(GpuBufferSlice into, boolean read, boolean write, Operation<GpuBufferSlice.MappedView> open) {
        GpuBufferSlice.MappedView small = Small.write(into);
        return small != null ? small : open.call(into, read, write);
    }
}
