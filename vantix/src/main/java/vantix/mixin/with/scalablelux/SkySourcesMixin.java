package vantix.mixin.with.scalablelux;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import vantix.perf.SkyHeights;

/** ScalableLux doesn't keep how far down the sky's light comes, but some mods ask for it and stop the game when it's missing. It's worked out when asked for. */
@Mixin(ChunkAccess.class)
public abstract class SkySourcesMixin implements SkyHeights {
    @Shadow protected ChunkSkyLightSources skyLightSources;
    @Shadow @Final protected LevelHeightAccessor levelHeightAccessor;
    @Unique private boolean vantix$ours, vantix$old;

    @Inject(method = "getSkyLightSources", at = @At("HEAD"))
    private void vantix$make(CallbackInfoReturnable<ChunkSkyLightSources> cir) {
        if (skyLightSources == null || vantix$old) synchronized (this) {
            if (skyLightSources != null && !vantix$old) return;
            vantix$old = false;
            vantix$ours = true;
            ChunkSkyLightSources made = new ChunkSkyLightSources(levelHeightAccessor);
            made.fillFrom((ChunkAccess) (Object) this);
            skyLightSources = made;
        }
    }

    @Inject(method = "initializeLightSources", at = @At("TAIL"))
    private void vantix$changed(CallbackInfo ci) { vantix$changed(); }

    @Override public void vantix$changed() { if (vantix$ours) vantix$old = true; }
}
