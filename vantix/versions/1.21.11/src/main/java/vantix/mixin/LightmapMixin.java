package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.profiling.Profiler;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.perf.Lightmaps;

/** Leaves the light texture as it is while it wouldn't look any different. */
@Mixin(LightTexture.class)
public abstract class LightmapMixin {
    @Shadow @Final private GameRenderer renderer;
    @Unique private final Lightmaps vantix$last = new Lightmaps();

    @Inject(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/GpuDevice;createCommandEncoder()Lcom/mojang/blaze3d/systems/CommandEncoder;"), cancellable = true)
    private void vantix$same(float part, CallbackInfo ci, @Local(ordinal = 0) int skyColor, @Local Vector3f ambient, @Local(ordinal = 1) float ambientLight,
                             @Local(ordinal = 2) float sky, @Local(ordinal = 4) float darkness, @Local(ordinal = 5) float darkScale,
                             @Local(ordinal = 7) float nightVision, @Local(ordinal = 8) float torches, @Local(ordinal = 9) float gamma) {
        if (!vantix$last.add(torches).add(sky).add(nightVision).add(darkScale).add(renderer.getDarkenWorldAmount(part)).add(Math.max(0, gamma - darkness))
                .add(ambientLight).add(ARGB.vector3fFromRGB24(skyColor)).add(ambient).same()) return;
        Profiler.get().pop();
        ci.cancel();
    }
}
