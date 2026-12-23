package vantix.mixin.with.scalablelux;

import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import vantix.perf.LightSpread;

@Mixin(ClientLevel.class)
public abstract class LightNowMixin {
    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"))
    private void vantix$now(CallbackInfo ci) { LightSpread.now(); }
}
