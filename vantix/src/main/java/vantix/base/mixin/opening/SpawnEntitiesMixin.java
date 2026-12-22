package vantix.base.mixin.opening;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Doesn't stop the server until the mobs of all 49 chunks around a joining player are there, only those of their own chunk. */
@Mixin(targets = "net.minecraft.server.network.config.PrepareSpawnTask$Ready")
abstract class SpawnEntitiesMixin {
    @ModifyArg(method = "spawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;waitForEntities(Lnet/minecraft/world/level/ChunkPos;I)V"), index = 1)
    private int vantix$ownChunk(int around) {
        return 0;
    }
}
