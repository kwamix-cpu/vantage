package vantix.speed.mixin.rest;

import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.speed.Rests;

/** A shulker box that is closed and stays so. */
@Mixin(ShulkerBoxBlockEntity.class)
abstract class ShulkerBoxMixin {
    @Shadow private ShulkerBoxBlockEntity.AnimationStatus animationStatus;
    @Shadow private float progressOld;

    @Inject(method = "updateAnimation", at = @At("RETURN"))
    private void vantix$done(CallbackInfo ci) {
        if (animationStatus == ShulkerBoxBlockEntity.AnimationStatus.CLOSED && progressOld == 0) ((Rests) this).vantix$rest();
    }

    @Inject(method = "triggerEvent", at = @At("RETURN"))
    private void vantix$opened(CallbackInfoReturnable<Boolean> ci) { ((Rests) this).vantix$wake(); }
}
