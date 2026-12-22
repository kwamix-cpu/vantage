package vantix.base.mixin.memory;

import net.minecraft.client.multiplayer.ClientChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.memory.Leaving;

/** Empties a world's list of chunks when it's left. */
@Mixin(ClientChunkCache.class)
abstract class ChunkCacheMixin implements Leaving.Chunks {
    @Unique private Leaving.World vantix$chunks;

    @Override
    public void vantix$store(Leaving.World list) {
        vantix$chunks = list;
    }

    @Override
    public void vantix$letGo() {
        if (vantix$chunks != null) vantix$chunks.vantix$letGo();
    }
}
