package vantage.mixin;

import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.state.level.WorldBorderRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.sugar.Local;
import vantage.config.Extras.World;

/** The world border hidden or in your colour. */
@Mixin(WorldBorderRenderer.class)
public abstract class WorldLookMixin {
    @Inject(method = "extract", at = @At("TAIL"), require = 0)
    private void vantage$border(CallbackInfo ci, @Local(argsOnly = true) WorldBorderRenderState state) {
        if (World.BORDER.on()) state.alpha = 0;
        else if (World.BORDER_COLORED.on()) {
            state.tint = World.BORDER_COLOR.argb();
            state.alpha *= (state.tint >>> 24) / 255.0;
        }
    }
}
