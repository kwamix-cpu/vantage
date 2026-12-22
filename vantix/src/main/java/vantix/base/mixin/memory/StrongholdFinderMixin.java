package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.world.Strongholds;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Looks for the strongholds when they're needed, see {@link Strongholds}. */
@Mixin(ChunkGeneratorStructureState.class)
abstract class StrongholdFinderMixin implements Strongholds.Finder {
    @Shadow @Final private Map<ConcentricRingsStructurePlacement, CompletableFuture<List<ChunkPos>>> ringPositions;

    @WrapMethod(method = "generateRingPositions")
    private CompletableFuture<List<ChunkPos>> vantix$later(Holder<StructureSet> structures, ConcentricRingsStructurePlacement placement, Operation<CompletableFuture<List<ChunkPos>>> find) {
        return new Strongholds.Places(() -> find.call(structures, placement));
    }

    @Override
    public void vantix$find(ConcentricRingsStructurePlacement placement) {
        if (ringPositions.get(placement) instanceof Strongholds.Places places) places.start();
    }

    @Override
    public void vantix$findAll() {
        for (CompletableFuture<List<ChunkPos>> places : ringPositions.values()) if (places instanceof Strongholds.Places p) p.start();
    }
}
