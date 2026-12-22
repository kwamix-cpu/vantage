package vantix.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;

/** The pieces of a structure remember what they have put down already, so two chunks can't build the same one at once. */
@Mixin(StructureStart.class)
public abstract class OnePlacerMixin {
    @WrapMethod(method = "placeInChunk")
    private void vantix$one(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, Operation<Void> place) {
        synchronized (this) { place.call(level, structures, generator, random, box, chunk); }
    }
}
