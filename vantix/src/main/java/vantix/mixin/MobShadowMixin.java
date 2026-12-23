package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Ground;

/** See {@link Ground}. */
@Mixin(EntityRenderer.class)
public abstract class MobShadowMixin {
    @WrapOperation(method = "extractShadowPiece", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ChunkAccess;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState vantix$block(ChunkAccess chunk, BlockPos pos, Operation<BlockState> look) {
        long at = pos.asLong();
        BlockState known = Ground.block(at);
        return known != null ? known : Ground.block(at, look.call(chunk, pos));
    }

    @WrapOperation(method = "extractShadowPiece", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getMaxLocalRawBrightness(Lnet/minecraft/core/BlockPos;)I"))
    private int vantix$light(Level level, BlockPos pos, Operation<Integer> look) {
        long at = pos.asLong();
        int known = Ground.light(at);
        return known >= 0 ? known : Ground.light(at, look.call(level, pos));
    }
}
