package vantix.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStatusTask;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.world.gen.Steps;

import java.util.concurrent.CompletableFuture;

@Mixin(ChunkStep.class)
public abstract class StepMixin {
    @WrapOperation(method = "apply", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/status/ChunkStatusTask;doWork(Lnet/minecraft/world/level/chunk/status/WorldGenContext;Lnet/minecraft/world/level/chunk/status/ChunkStep;Lnet/minecraft/util/StaticCache2D;Lnet/minecraft/world/level/chunk/ChunkAccess;)Ljava/util/concurrent/CompletableFuture;", ordinal = 0))
    private CompletableFuture<ChunkAccess> vantix$turn(ChunkStatusTask task, WorldGenContext world, ChunkStep step, StaticCache2D<GenerationChunkHolder> near, ChunkAccess chunk, Operation<CompletableFuture<ChunkAccess>> work) {
        ChunkStatus to = step.targetStatus();
        if (to != ChunkStatus.FEATURES && to != ChunkStatus.INITIALIZE_LIGHT && to != ChunkStatus.SPAWN) return work.call(task, world, step, near, chunk);
        return Steps.turn(world, to, chunk, () -> work.call(task, world, step, near, chunk));
    }
}
