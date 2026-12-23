package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Small;

/** See {@link Small}. */
@Mixin(DynamicGpuDataStorageMapped.class)
public abstract class SmallWriteMixin {
    @WrapOperation(method = {"writeData(Lnet/minecraft/client/renderer/DynamicGpuDataStorage$DynamicGpuData;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;", "writeData([Lnet/minecraft/client/renderer/DynamicGpuDataStorage$DynamicGpuData;)[Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;", "writeDataBatched", "writeDataBatchedMultiple"}, at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;map(ZZ)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice$MappedView;"))
    private GpuBufferSlice.MappedView vantix$open(GpuBufferSlice into, boolean read, boolean write, Operation<GpuBufferSlice.MappedView> open) {
        GpuBufferSlice.MappedView small = Small.write(into);
        return small != null ? small : open.call(into, read, write);
    }
}
