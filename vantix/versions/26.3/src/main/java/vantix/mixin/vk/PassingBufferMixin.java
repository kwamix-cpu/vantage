package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.device.GpuDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.Memory;

import java.util.function.Supplier;

/** The corners of a picture's mobs, items and text. They can be written to without a copy in between, and come and go. */
@Mixin(targets = "net.minecraft.client.renderer.StagedVertexBuffer$GpuBufferPool")
public abstract class PassingBufferMixin {
    @WrapOperation(method = "acquire", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuDevice;createBuffer(Ljava/util/function/Supplier;IJ)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;"))
    private GpuBuffer vantix$make(GpuDevice device, Supplier<String> label, int usage, long size, Operation<GpuBuffer> make) {
        int corners = GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_VERTEX, order = GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_INDEX;
        if (usage == corners || usage == order) usage |= GpuBuffer.USAGE_MAP_WRITE;
        Memory.passing(true);
        try {
            return make.call(device, label, usage, size);
        } finally {
            Memory.passing(false);
        }
    }
}
