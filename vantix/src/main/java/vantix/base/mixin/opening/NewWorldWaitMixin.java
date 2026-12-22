package vantix.base.mixin.opening;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Doesn't keep a new world's loading screen up for another half a second once the world is ready. */
@Mixin(Minecraft.class)
abstract class NewWorldWaitMixin {
    @ModifyArg(method = "doWorldLoad", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/LevelLoadTracker;<init>(J)V"))
    private long vantix$now(long wait) {
        return 0;
    }
}
