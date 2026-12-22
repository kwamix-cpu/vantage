package vantix.speed.mixin.rest;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.speed.Idle;
import vantix.speed.Watched;

@Mixin(LevelChunk.class)
abstract class ChunkBlocksMixin {
    @Shadow @Final private Level level;

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void vantix$changed(BlockPos at, BlockState state, int flags, CallbackInfoReturnable<BlockState> ci) {
        Idle.Watch w = ((Watched) level).vantix$blocks();
        if (!w.isEmpty() && ci.getReturnValue() != null) w.wake(at.asLong());
    }
}
