package vantage.mixin;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.tweaks.DamageTint;
import vantage.tweaks.TintSpot;

/** The damage tint's fading and its colour for each cause. */
@Mixin(LivingEntityRenderer.class)
public abstract class TintSpotMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("RETURN"), require = 0)
    private void vantage$spot(LivingEntity e, LivingEntityRenderState state, float partial, CallbackInfo ci) {
        ((TintSpot) state).vantage$tintSpot(state.hasRedOverlay && DamageTint.moves() ? DamageTint.spot(e, partial) : -1);
    }

    @Inject(method = "getOverlayCoords", at = @At("RETURN"), cancellable = true, require = 0)
    private static void vantage$coords(LivingEntityRenderState state, float white, CallbackInfoReturnable<Integer> cir) {
        int spot = ((TintSpot) state).vantage$tintSpot();
        if (spot >= 0 && state.hasRedOverlay) cir.setReturnValue(spot);
    }
}
