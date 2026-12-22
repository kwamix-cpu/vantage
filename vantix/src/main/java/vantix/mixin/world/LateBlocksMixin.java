package vantix.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Between looking for where the sky ends in a chunk and marking the chunk as ready for light, the game misses what the
 * chunks next to it still build there, and leaves it too bright under those blocks for good. A chunk has its light engine
 * from the moment it looked, so from then on every block counts.
 */
@Mixin(ProtoChunk.class)
abstract class LateBlocksMixin {
    @Shadow private volatile LevelLightEngine lightEngine;

    @WrapOperation(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/status/ChunkStatus;isOrAfter(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Z", ordinal = 0))
    private boolean vantix$tell(ChunkStatus now, ChunkStatus light, Operation<Boolean> ready) { return lightEngine != null || ready.call(now, light); }
}
