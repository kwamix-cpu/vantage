package vantix.base.mixin.opening;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.CompletableFuture;

/**
 * Lets the player into a world as soon as the chunk they stand in is there. The game waits for all 49 around them; those
 * are still asked for at the same moment, and keep loading while the player joins.
 */
@Mixin(targets = "net.minecraft.server.network.config.PrepareSpawnTask$Preparing")
abstract class SpawnWaitMixin {
    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerChunkCache;addTicketAndLoadWithRadius(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;I)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<?> vantix$waitForOne(ServerChunkCache chunks, TicketType type, ChunkPos spawn, int around, Operation<CompletableFuture<?>> load) {
        chunks.addTicketWithRadius(type, spawn, around);
        return load.call(chunks, type, spawn, 0);
    }
}
