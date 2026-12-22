package vantage.mixin;

import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.vantix.Still;

/** The light in a section changed, so its still blocks get new shading. */
@Mixin(ClientChunkCache.class)
public abstract class StillLightMixin {
    @Inject(method = "onLightUpdate", at = @At("HEAD"), require = 0)
    private void vantage$light(LightLayer layer, SectionPos pos, CallbackInfo ci) { Still.changed(pos.x(), pos.y(), pos.z()); }
}
