package vantix.speed.mixin.world;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Ease;

@Mixin(MinecraftServer.class)
abstract class EaseMixin {
    @Inject(method = "tickServer", at = @At("TAIL"))
    private void vantix$ease(CallbackInfo ci) { Ease.tick((MinecraftServer) (Object) this); }
}
