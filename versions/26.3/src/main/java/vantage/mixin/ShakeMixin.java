package vantage.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.config.Extras.Shake;
import vantage.tweaks.Visuals;

/** Walking and damage shake for the world and your hand apart, each as strong as you like, and night vision's strength. */
@Mixin(GameRenderer.class)
public abstract class ShakeMixin {
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V"), require = 0)
    private void vantage$worldbob(GameRenderer self, net.minecraft.client.renderer.state.level.CameraRenderState camera, PoseStack pose, Operation<Void> game) { Visuals.shake(pose, Shake.WORLD_BOB, () -> game.call(self, camera, pose)); }

    @WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V"), require = 0)
    private void vantage$handbob(GameRenderer self, net.minecraft.client.renderer.state.level.CameraRenderState camera, PoseStack pose, Operation<Void> game) { Visuals.shake(pose, Shake.HAND_BOB, () -> game.call(self, camera, pose)); }

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobHurt(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V"), require = 0)
    private void vantage$worldhurt(GameRenderer self, net.minecraft.client.renderer.state.level.CameraRenderState camera, PoseStack pose, Operation<Void> game) { Visuals.shake(pose, Shake.WORLD_HURT, () -> game.call(self, camera, pose)); }

    @WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobHurt(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V"), require = 0)
    private void vantage$handhurt(GameRenderer self, net.minecraft.client.renderer.state.level.CameraRenderState camera, PoseStack pose, Operation<Void> game) { Visuals.shake(pose, Shake.HAND_HURT, () -> game.call(self, camera, pose)); }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$noHand(CallbackInfo ci) { if (vantage.tweaks.Zoom.hidesHand()) ci.cancel(); }

    @Inject(method = "nightVisionScale", at = @At("RETURN"), cancellable = true, require = 0)
    private static void vantage$nightVision(LivingEntity e, float a, CallbackInfoReturnable<Float> cir) {
        float game = cir.getReturnValueF(), now = Visuals.nightVision(game);
        if (now != game) cir.setReturnValue(now);
    }
}
