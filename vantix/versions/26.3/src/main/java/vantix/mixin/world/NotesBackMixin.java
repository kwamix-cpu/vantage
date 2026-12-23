package vantix.mixin.world;

import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBufferPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.Notes;

/** See {@link Notes}. */
@Mixin(RandomState.class)
public abstract class NotesBackMixin {
    @Inject(method = "releaseDensityBufferPool", at = @At("HEAD"))
    private void vantix$back(DensityBufferPool place, CallbackInfo ci) { ((Notes) place).vantix$back(); }
}
