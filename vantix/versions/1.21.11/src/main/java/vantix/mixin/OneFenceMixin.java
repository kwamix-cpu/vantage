package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuFence;
import com.mojang.blaze3d.systems.CommandEncoder;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.OneFence;

/** See {@link OneFence}. */
@Mixin(MappableRingBuffer.class)
public abstract class OneFenceMixin {
    @WrapOperation(method = "rotate", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;createFence()Lcom/mojang/blaze3d/buffers/GpuFence;"))
    private GpuFence vantix$one(CommandEncoder encoder, Operation<GpuFence> own) { return new OneFence(); }
}
