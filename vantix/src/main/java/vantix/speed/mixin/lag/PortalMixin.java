package vantix.speed.mixin.lag;

import net.minecraft.world.entity.PortalProcessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.speed.Lag;

@Mixin(PortalProcessor.class)
abstract class PortalMixin {
    @Shadow private int portalTime;
    @Shadow private boolean insidePortalThisTick;

    @Inject(method = "processPortalTeleportation", at = @At("HEAD"))
    private void vantix$wait(ServerLevel level, Entity who, boolean may, CallbackInfoReturnable<Boolean> ci) {
        if (insidePortalThisTick && may) portalTime += Lag.extra();
    }
}
