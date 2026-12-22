package vantix.mixin.world;

import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.world.light.Together;

/** Both kinds of light at once, see {@link Together}. */
@Mixin(LevelLightEngine.class)
abstract class BothLightsMixin {
    @Shadow @Final private LightEngine<?, ?> blockEngine;
    @Shadow @Final private LightEngine<?, ?> skyEngine;

    @Inject(method = "runLightUpdates", at = @At("HEAD"), cancellable = true)
    private void vantix$both(CallbackInfoReturnable<Integer> cir) {
        if (blockEngine != null && skyEngine != null) cir.setReturnValue(Together.run(blockEngine, skyEngine));
    }
}
