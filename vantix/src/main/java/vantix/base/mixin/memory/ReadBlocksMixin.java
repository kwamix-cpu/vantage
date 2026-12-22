package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.memory.EmptyBlocks;

/** Keeps the parts of a server's chunks that are one block throughout as just that block, see {@link EmptyBlocks}. */
@Mixin(LevelChunkSection.class)
abstract class ReadBlocksMixin {
    // the first are the blocks, the second the biomes
    @WrapOperation(method = "read", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/PalettedContainer;read(Lnet/minecraft/network/FriendlyByteBuf;)V", ordinal = 0))
    private void vantix$read(PalettedContainer<?> blocks, FriendlyByteBuf sent, Operation<Void> read) {
        int start = sent.readerIndex();
        read.call(blocks, sent);
        FriendlyByteBuf shorter = EmptyBlocks.shorter(sent, start);
        if (shorter != null) read.call(blocks, shorter);
    }
}
