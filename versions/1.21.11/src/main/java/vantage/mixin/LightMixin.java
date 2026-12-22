package vantage.mixin;

import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vantage.tweaks.Visuals;

/** Fullbright: the night vision light without the effect, and no pulsing dark. */
@Mixin(LightTexture.class)
public abstract class LightMixin {
    @ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 3), require = 0)
    private float vantage$bright(float nightVision) { return Math.max(nightVision, Visuals.fullbright()); }

    @ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 4), require = 0)
    private float vantage$noDark(float darkness) { return vantage.config.Extras.Light.FULLBRIGHT.on() ? 0 : darkness; }
}
