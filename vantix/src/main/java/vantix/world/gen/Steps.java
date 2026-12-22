package vantix.world.gen;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.WorldGenContext;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** The steps of making a chunk that touch chunks another one may be working on. */
public final class Steps {
    private Steps() {}

    /** One for each world. */
    public interface Holder { Turns vantix$turns(); }

    public static CompletableFuture<ChunkAccess> turn(WorldGenContext world, ChunkStatus to, ChunkAccess chunk, Supplier<CompletableFuture<ChunkAccess>> work) {
        Turns turns = ((Holder) world.lightEngine()).vantix$turns();
        int x = chunk.getPos().getMinBlockX() >> 4, z = chunk.getPos().getMinBlockZ() >> 4;
        if (to == ChunkStatus.INITIALIZE_LIGHT) return turns.take(x, z, 0, work);
        // animals are made with things of the world that only one may use at a time
        if (to == ChunkStatus.SPAWN) return turns.take(x, z, 1, () -> { synchronized (turns.animals) { return work.get(); } });
        return turns.take(x, z, 1, work);
    }
}
