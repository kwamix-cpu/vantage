package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.config.Looks;

/** As if it's dry, for what's drawn. */
@Mixin(WeatherEffectRenderer.class)
public abstract class RainMixin {
    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float vantix$dry(float rain) { return Looks.Sky.WEATHER.on() ? rain : 0; }
}
