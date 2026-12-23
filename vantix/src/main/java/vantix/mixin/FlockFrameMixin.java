package vantix.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.particle.Flock;

/** What the server says and what the world does next may change blocks, so nothing moves by then. */
@Mixin(value = Minecraft.class, priority = 900)
public abstract class FlockFrameMixin {
    @Inject(method = {"runTick", "tick"}, at = @At("HEAD"))
    private void vantix$finish(CallbackInfo ci) { Flock.finish(); }
}
