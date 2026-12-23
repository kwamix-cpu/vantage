package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.terrain.Chunks;

/** Remembers where the fog ends, as nothing behind it has to be drawn. */
@Mixin(FogRenderer.class)
public abstract class FogEndMixin {
    @Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;updateBuffer(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"))
    private void vantix$end(CallbackInfoReturnable<Vector4f> cir, @Local FogData fog) {
        Chunks.fogEnd = fog.environmentalEnd;
        Chunks.farEnd = fog.renderDistanceEnd;
    }
}
