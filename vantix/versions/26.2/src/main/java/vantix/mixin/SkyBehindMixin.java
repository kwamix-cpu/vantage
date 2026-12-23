package vantix.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vantix.draw.Behind;
import vantix.draw.LateSky;

/** A sky that's drawn late goes behind what is there. See {@link LateSky}. */
@Mixin(SkyRenderer.class)
public abstract class SkyBehindMixin {
    @ModifyArg(method = "*", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
    private RenderPipeline vantix$behind(RenderPipeline usual) { return LateSky.drawing() ? Behind.of(usual) : usual; }
}
