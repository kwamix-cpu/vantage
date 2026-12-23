package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.terrain.Rain;

/** The fog in rain asks for the biome and the light where you are once a tick, not for every frame. */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class RainFogMixin {
    @Unique private Holder<Biome> vantix$biome;
    @Unique private BlockPos vantix$at = BlockPos.ZERO;
    @Unique private int vantix$tick, vantix$light = -1;

    @WrapOperation(method = "updateRainFogState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"))
    private Holder<Biome> vantix$biome(ClientLevel level, BlockPos pos, Operation<Holder<Biome>> look) {
        int now = Rain.now();
        if (vantix$biome == null || vantix$tick != now || !vantix$at.equals(pos)) {
            vantix$biome = look.call(level, pos);
            vantix$at = pos.immutable();
            vantix$tick = now;
            vantix$light = -1;
        }
        return vantix$biome;
    }

    @WrapOperation(method = "updateRainFogState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/lighting/LayerLightEventListener;getLightValue(Lnet/minecraft/core/BlockPos;)I"))
    private int vantix$light(LayerLightEventListener light, BlockPos pos, Operation<Integer> look) {
        if (!vantix$at.equals(pos)) return look.call(light, pos);
        if (vantix$light < 0) vantix$light = look.call(light, pos);
        return vantix$light;
    }
}
