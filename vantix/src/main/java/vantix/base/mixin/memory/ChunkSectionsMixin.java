package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.memory.EmptySection;

/**
 * A finished chunk has a stand-in for the code that makes the chunks next to it, which passes everything on to the
 * finished one. The game still fills each stand-in with 24 empty sections of its own. Nothing ever changes those, and
 * only the biomes in them are read, so here all stand-ins share one.
 */
@Mixin(ChunkAccess.class)
abstract class ChunkSectionsMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ChunkAccess;replaceMissingSections(Lnet/minecraft/world/level/chunk/PalettedContainerFactory;[Lnet/minecraft/world/level/chunk/LevelChunkSection;)V"))
    private void vantix$shareSections(PalettedContainerFactory factory, LevelChunkSection[] sections, Operation<Void> fill) {
        if (!((Object) this instanceof ImposterProtoChunk)) {
            fill.call(factory, sections);
            return;
        }
        LevelChunkSection empty = EmptySection.of(factory);
        for (int i = 0; i < sections.length; i++) if (sections[i] == null) sections[i] = empty;
    }
}
