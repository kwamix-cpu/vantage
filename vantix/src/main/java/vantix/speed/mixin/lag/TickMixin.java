package vantix.speed.mixin.lag;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Lag;

@Mixin(MinecraftServer.class)
abstract class TickMixin {
    @Shadow public abstract ServerTickRateManager tickRateManager();

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void vantix$starts(CallbackInfo ci) { Lag.starts(); }

    @Inject(method = "tickServer", at = @At("TAIL"))
    private void vantix$ends(CallbackInfo ci) {
        ServerTickRateManager r = tickRateManager();
        Lag.ends(this, r.millisecondsPerTick(), r.runsNormally() && !r.isSprinting());
    }
}
