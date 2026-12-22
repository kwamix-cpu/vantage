package vantage.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import vantage.config.Extras.Overlays;
import vantage.tweaks.Visuals;

/** Fire, water and blocks over your eyes, and the totem that pops up. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectMixin {
    @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vantage$hideFire(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        if (Visuals.hideFire()) {
            ci.cancel();
            return;
        }
        pose.pushPose();
        pose.translate(0, -Visuals.fireDrop(), 0);
    }

    @Inject(method = "submitFire", at = @At("TAIL"), require = 0)
    private static void vantage$afterFire(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) { pose.popPose(); }

    @ModifyConstant(method = "buildFireQuad", constant = @Constant(intValue = -436207617), require = 0)
    private static int vantage$fire(int color) { return Math.round((color >>> 24) * Overlays.FIRE.pct()) << 24 | color & 0xFFFFFF; }

    @Inject(method = "submitWater", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vantage$hideWater(CallbackInfo ci) {
        if (Overlays.WATER.on()) ci.cancel();
    }

    @Inject(method = "submitBlockSprite", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vantage$hideBlock(CallbackInfo ci) {
        if (Overlays.BLOCK.on()) ci.cancel();
    }

    @Inject(method = "renderItemActivationAnimation", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$hideTotem(CallbackInfo ci) {
        if (Overlays.TOTEM.i() == 0) ci.cancel();
    }

    @Inject(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", shift = At.Shift.AFTER), require = 0)
    private void vantage$totemSize(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        float k = Overlays.TOTEM.pct();
        if (k != 1) pose.scale(k, k, k);
    }
}
