package vantix.base.mixin.memory;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Works out how warm it is somewhere each time: that's quicker than the game's 1024 remembered places for every biome and thread. */
@Mixin(Biome.class)
abstract class BiomeTemperatureMixin {
    @Shadow
    private float getHeightAdjustedTemperature(BlockPos pos, int seaLevel) {
        throw new AssertionError();
    }

    @Inject(method = "getTemperature", at = @At("HEAD"), cancellable = true)
    private void vantix$temperature(BlockPos pos, int seaLevel, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(getHeightAdjustedTemperature(pos, seaLevel));
    }
}
