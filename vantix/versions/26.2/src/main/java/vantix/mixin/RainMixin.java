package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.terrain.Rain;

/** The columns of rain and snow, see {@link Rain}. */
@Mixin(WeatherEffectRenderer.class)
public abstract class RainMixin {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Biome.Precipitation vantix$falls(ClientLevel level, BlockPos pos, Operation<Biome.Precipitation> look) {
        Biome.Precipitation falls = Rain.falls(level, pos);
        return falls != null ? falls : Rain.falls(level, pos, look.call(level, pos));
    }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/LightCoordsUtil;getLightCoords(Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/core/BlockPos;)I"))
    private int vantix$light(BlockAndLightGetter from, BlockPos pos, Operation<Integer> look) {
        if (!(from instanceof Level level)) return look.call(from, pos);
        return Rain.isLit(level, pos) ? Rain.light(level, pos) : Rain.light(level, pos, look.call(from, pos));
    }
}
