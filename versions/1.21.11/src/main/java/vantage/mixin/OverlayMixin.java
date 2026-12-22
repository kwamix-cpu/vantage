package vantage.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantage.config.Extras.Overlays;
import vantage.tweaks.Visuals;

/** The vignette, pumpkin, frost and portal over your screen. */
@Mixin(Gui.class)
public abstract class OverlayMixin {
    @Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$vignette(GuiGraphics g, net.minecraft.world.entity.Entity camera, CallbackInfo ci) {
        if (Visuals.hideVignette()) ci.cancel();
    }

    @ModifyArg(method = "renderVignette", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIII)V"), index = 10, require = 0)
    private int vantage$vignetteColor(int color) { return Visuals.vignette(color); }

    @ModifyVariable(method = "renderTextureOverlay", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float vantage$overlay(float alpha, @Local(argsOnly = true) Identifier texture) { return Visuals.overlay(texture.getPath(), alpha); }

    @ModifyVariable(method = "renderPortalOverlay", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float vantage$portal(float alpha) { return alpha * Overlays.PORTAL.pct(); }

    @Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$noPortal(GuiGraphics g, float alpha, CallbackInfo ci) {
        if (Overlays.PORTAL.i() == 0) ci.cancel();
    }
}
