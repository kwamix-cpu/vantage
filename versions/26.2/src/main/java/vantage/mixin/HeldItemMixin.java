package vantage.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import vantage.config.Extras.Shake;
import vantage.tweaks.Visuals;

/** Moves, turns and resizes what you hold. */
@Mixin(ItemInHandRenderer.class)
public abstract class HeldItemMixin {
    private static boolean vantage$right(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND == (Minecraft.getInstance().options.mainHand().get() == HumanoidArm.RIGHT);
    }

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER), require = 0)
    private void vantage$move(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) InteractionHand hand) {
        Visuals.moveItem(pose, stack, vantage$right(hand));
    }

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"), require = 0)
    private void vantage$turn(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) InteractionHand hand) {
        Visuals.turnItem(pose, stack, vantage$right(hand));
    }

    @ModifyConstant(method = "submitHandsWithItems", constant = @Constant(floatValue = 0.1F), require = 0)
    private float vantage$sway(float amount) { return Shake.SWAY.on() ? 0 : amount; }
}
