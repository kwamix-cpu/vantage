package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The loading screen closes when the world is there. The game keeps it for another half second in a new world. */
@Mixin(LevelLoadTracker.class)
public abstract class LevelReadyMixin {
    @ModifyExpressionValue(method = "isLevelReady", at = @At(value = "FIELD", target = "Lnet/minecraft/client/multiplayer/LevelLoadTracker;closeDelayMs:J"))
    private long vantix$now(long wait) { return 0; }
}
