package vantix.mixin.world;

import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.world.light.Together;

/**
 * Both kinds of light at once, see {@link Together}. Only for the server's own light thread: what the player sees has to
 * hear about new light on the thread that draws, so there one kind goes after the other.
 */
@Mixin(LevelLightEngine.class)
abstract class BothLightsMixin {
    @Shadow @Final private LightEngine<?, ?> blockEngine;
    @Shadow @Final private LightEngine<?, ?> skyEngine;

    @Inject(method = "runLightUpdates", at = @At("HEAD"), cancellable = true)
    private void vantix$both(CallbackInfoReturnable<Integer> cir) {
        if (blockEngine != null && skyEngine != null && (Object) this instanceof ThreadedLevelLightEngine) cir.setReturnValue(Together.run(blockEngine, skyEngine));
    }
}
