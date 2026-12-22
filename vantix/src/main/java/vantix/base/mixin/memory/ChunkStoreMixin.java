package vantix.base.mixin.memory;

import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.memory.Leaving;

import java.util.concurrent.atomic.AtomicReferenceArray;

/** The list of a world's chunks: tells the world where it is, and can be emptied. */
@Mixin(targets = "net.minecraft.client.multiplayer.ClientChunkCache$Storage")
abstract class ChunkStoreMixin implements Leaving.World {
    @Shadow @Final private AtomicReferenceArray<LevelChunk> chunks;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$made(ClientChunkCache world, int radius, CallbackInfo ci) {
        ((Leaving.Chunks) world).vantix$store(this);
    }

    @Override
    public void vantix$letGo() {
        for (int i = 0; i < chunks.length(); i++) chunks.set(i, null);
    }
}
