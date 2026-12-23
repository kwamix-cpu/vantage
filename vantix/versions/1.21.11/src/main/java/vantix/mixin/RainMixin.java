package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.terrain.Rain;

/** The columns of rain and snow, see {@link Rain}. */
@Mixin(WeatherEffectRenderer.class)
public abstract class RainMixin {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;getPrecipitationAt(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Biome.Precipitation vantix$falls(WeatherEffectRenderer self, Level level, BlockPos pos, Operation<Biome.Precipitation> look) {
        Biome.Precipitation falls = Rain.falls(level, pos);
        return falls != null ? falls : Rain.falls(level, pos, look.call(self, level, pos));
    }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"))
    private int vantix$light(BlockAndTintGetter from, BlockPos pos, Operation<Integer> look) {
        if (!(from instanceof Level level)) return look.call(from, pos);
        return Rain.isLit(level, pos) ? Rain.light(level, pos) : Rain.light(level, pos, look.call(from, pos));
    }
}
