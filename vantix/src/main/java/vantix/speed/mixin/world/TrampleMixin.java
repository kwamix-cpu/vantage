package vantix.speed.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.ai.goal.RemoveBlockGoal;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Loaded;

/** Zombies looking for turtle eggs. */
@Mixin(RemoveBlockGoal.class)
abstract class TrampleMixin {
    @WrapOperation(method = "isValidTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelReader;getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;"))
    private ChunkAccess vantix$there(LevelReader level, int x, int z, ChunkStatus status, boolean load, Operation<ChunkAccess> game) {
        return Loaded.knows(level) ? Loaded.chunk(level, x, z) : game.call(level, x, z, status, load);
    }
}
