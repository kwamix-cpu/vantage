package vantage.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.config.Extras;
import vantage.tweaks.Visuals;

/** Which bobbers are drawn, and the line's colour. */
@Mixin(FishingHookRenderer.class)
public abstract class FishingMixin {
    @Inject(method = "shouldRender*", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$hide(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) FishingHook hook) {
        if (Visuals.hideBobber(hook)) cir.setReturnValue(false);
    }

    @ModifyConstant(method = "stringVertex", constant = @Constant(intValue = -16777216), require = 0)
    private static int vantage$line(int color) { return Extras.World.LINE.argb(); }

    /** 26.3 draws its plain lines solid whatever their opacity. */
    @ModifyExpressionValue(method = "submit*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;lines()Lnet/minecraft/client/renderer/rendertype/RenderType;"), require = 0)
    private RenderType vantage$seeThrough(RenderType lines) { return Extras.World.LINE.argb() >>> 24 < 255 ? RenderTypes.linesTranslucent() : lines; }
}
