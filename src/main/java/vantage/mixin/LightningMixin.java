package vantage.mixin;

import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.config.Extras;

/** Lightning bolts not drawn. */
@Mixin(LightningBoltRenderer.class)
public abstract class LightningMixin {
    @Inject(method = "submit*", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$hide(CallbackInfo ci) {
        if (Extras.World.LIGHTNING.on()) ci.cancel();
    }
}
