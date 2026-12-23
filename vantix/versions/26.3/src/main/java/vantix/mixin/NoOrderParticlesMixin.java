package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.feature.QuadParticleFeatureRenderer;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** See {@link NoOrderMixin}. Particles of all kinds look right with the game's own shader for them. */
@Mixin(QuadParticleFeatureRenderer.class)
public abstract class NoOrderParticlesMixin {
    @ModifyExpressionValue(method = "getOitPipeline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/SingleQuadParticle$Layer;oitPipelineSet()Lnet/minecraft/client/renderer/oit/OitPipelineSet;"))
    private static OitPipelineSet vantix$any(OitPipelineSet own) { return own != null ? own : RenderPipelines.OIT_PARTICLE; }
}
