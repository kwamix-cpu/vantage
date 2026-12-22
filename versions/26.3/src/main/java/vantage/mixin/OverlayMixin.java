package vantage.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantage.config.Extras.Overlays;
import vantage.tweaks.Visuals;

/** The vignette, pumpkin, frost and portal over your screen. */
@Mixin(Hud.class)
public abstract class OverlayMixin {
    @Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$vignette(GuiGraphicsExtractor g, net.minecraft.world.entity.Entity camera, CallbackInfo ci) {
        if (Visuals.hideVignette()) ci.cancel();
    }

    @ModifyArg(method = "extractVignette", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIII)V"), index = 10, require = 0)
    private int vantage$vignetteColor(int color) { return Visuals.vignette(color); }

    @ModifyVariable(method = "extractTextureOverlay", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float vantage$overlay(float alpha, @Local(argsOnly = true) Identifier texture) { return Visuals.overlay(texture.getPath(), alpha); }

    @ModifyVariable(method = "extractPortalOverlay", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float vantage$portal(float alpha) { return alpha * Overlays.PORTAL.pct(); }

    @Inject(method = "extractPortalOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$noPortal(GuiGraphicsExtractor g, float alpha, CallbackInfo ci) {
        if (Overlays.PORTAL.i() == 0) ci.cancel();
    }
}
