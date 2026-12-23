package vantix.mixin.with.scalablelux;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import vantix.perf.LightSpread;

@Mixin(Minecraft.class)
public abstract class LightTickMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void vantix$tick(CallbackInfo ci) { LightSpread.tick(); }
}
