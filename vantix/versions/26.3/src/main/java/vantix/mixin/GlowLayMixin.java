package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Glow;

/** The finished lines are laid over the picture where there are any. */
@Mixin(RenderTarget.class)
public abstract class GlowLayMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "blitAndBlendToTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;draw(IIII)V"))
    private void vantix$part(CallbackInfo ci, @Local RenderPass pass) {
        int[] part = Glow.laying ? Glow.part(width, height) : null;
        if (part != null) pass.enableScissor(part[0], part[1], part[2], part[3]);
    }
}
