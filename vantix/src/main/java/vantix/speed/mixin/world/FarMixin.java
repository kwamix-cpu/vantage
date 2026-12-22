package vantix.speed.mixin.world;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Far;

@Mixin(ServerLevel.class)
abstract class FarMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void vantix$rest(Entity e, CallbackInfo ci) { if (Far.rests((ServerLevel) (Object) this, e)) ci.cancel(); }
}
