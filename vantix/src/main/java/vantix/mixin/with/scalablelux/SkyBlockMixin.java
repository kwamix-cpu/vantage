package vantix.mixin.with.scalablelux;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import vantix.perf.SkyHeights;

@Mixin({LevelChunk.class, ProtoChunk.class})
public abstract class SkyBlockMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void vantix$changed(CallbackInfoReturnable<BlockState> cir) { if (cir.getReturnValue() != null) ((SkyHeights) this).vantix$changed(); }
}
