package vantix.base.mixin.memory;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Doesn't collect or send how the game is played. */
@Mixin(Minecraft.class)
abstract class TelemetryMixin {
    @Inject(method = "allowsTelemetry", at = @At("HEAD"), cancellable = true)
    private void vantix$none(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
