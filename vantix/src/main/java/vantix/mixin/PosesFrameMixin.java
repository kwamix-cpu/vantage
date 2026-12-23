package vantix.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Poses;

/** Tells {@link Poses} that a frame begins. */
@Mixin(Minecraft.class)
public abstract class PosesFrameMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void vantix$frame(CallbackInfo ci) { Poses.frame(); }
}
