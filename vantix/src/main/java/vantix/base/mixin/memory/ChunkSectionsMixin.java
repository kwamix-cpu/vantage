package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A finished chunk has a stand-in for the code that makes the chunks next to it, which passes everything on to the
 * finished one. The game still fills each stand-in with 24 empty sections that nothing ever sees; here it isn't.
 */
@Mixin(ChunkAccess.class)
abstract class ChunkSectionsMixin {
    @WrapWithCondition(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ChunkAccess;replaceMissingSections(Lnet/minecraft/world/level/chunk/PalettedContainerFactory;[Lnet/minecraft/world/level/chunk/LevelChunkSection;)V"))
    private boolean vantix$needsSections(PalettedContainerFactory factory, LevelChunkSection[] sections) {
        return !((Object) this instanceof ImposterProtoChunk);
    }
}
