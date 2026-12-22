package vantage.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.config.Extras.Shake;
import vantage.tweaks.Visuals;

/** Walking and damage shake for the world and your hand apart, and night vision's strength. */
@Mixin(GameRenderer.class)
public abstract class ShakeMixin {
    @WrapWithCondition(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"), require = 0)
    private boolean vantage$worldbob(GameRenderer self, PoseStack pose, float a) { return !Shake.WORLD_BOB.on(); }

    @WrapWithCondition(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"), require = 0)
    private boolean vantage$handbob(GameRenderer self, PoseStack pose, float a) { return !Shake.HAND_BOB.on(); }

    @WrapWithCondition(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobHurt(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"), require = 0)
    private boolean vantage$worldhurt(GameRenderer self, PoseStack pose, float a) { return !Shake.WORLD_HURT.on(); }

    @WrapWithCondition(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobHurt(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"), require = 0)
    private boolean vantage$handhurt(GameRenderer self, PoseStack pose, float a) { return !Shake.HAND_HURT.on(); }

    @Inject(method = "getNightVisionScale", at = @At("RETURN"), cancellable = true, require = 0)
    private static void vantage$nightVision(LivingEntity e, float a, CallbackInfoReturnable<Float> cir) {
        float game = cir.getReturnValueF(), now = Visuals.nightVision(game);
        if (now != game) cir.setReturnValue(now);
    }
}
