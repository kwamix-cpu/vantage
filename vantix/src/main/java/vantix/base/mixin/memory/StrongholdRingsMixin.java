package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.world.Strongholds;

/** Knows without looking that there are no strongholds near the middle of the world. */
@Mixin(ConcentricRingsStructurePlacement.class)
abstract class StrongholdRingsMixin {
    @Shadow @Final private int distance;

    @WrapMethod(method = "isPlacementChunk")
    private boolean vantix$tooClose(ChunkGeneratorStructureState world, int x, int z, Operation<Boolean> isPlace) {
        double nearest = Strongholds.nearest(distance), chunks = Math.sqrt((double) x * x + (double) z * z);
        if (Strongholds.near(chunks, nearest)) ((Strongholds.Finder) world).vantix$find((ConcentricRingsStructurePlacement) (Object) this);
        return chunks >= nearest && isPlace.call(world, x, z);
    }
}
