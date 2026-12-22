package vantix.world;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Where the strongholds are. The game works that out every time a world opens, by looking for the right biome around all
 * 128 of them, and holds up the first chunks it makes until that's done. The nearest one can't be closer than a certain
 * distance though, so here that starts once somebody gets near that distance or asks for a stronghold, and otherwise in
 * the background when the world has been open for a while.
 */
public final class Strongholds {
    private Strongholds() {}

    /** How much earlier than needed the search starts, in chunks: farther than anyone sees or flies while it runs. */
    private static final int AHEAD = 48;
    /** Ticks after which a world is open and its first chunks are there. */
    public static final int SETTLED = 400;

    public interface Finder {
        /** Starts looking for the strongholds, without waiting for them. */
        void vantix$find(ConcentricRingsStructurePlacement placement);

        void vantix$findAll();
    }

    /**
     * Within how many chunks of the middle of the world there can't be any. The first ring is put at 4 times the distance
     * between rings, give or take 1.25 times it. It is then rounded to a chunk, and moved up to 112 blocks (7 chunks) both ways
     * to a fitting biome.
     */
    public static double nearest(int distance) {
        return Math.max(0, distance * 2.75 - Math.sqrt(2) * 7.5 - 1);
    }

    /** Whether the search should start, for a chunk that is this far out. */
    public static boolean near(double chunks, double nearest) {
        return chunks > nearest - AHEAD;
    }

    /** The places, looked for when they're first asked for. */
    public static final class Places extends CompletableFuture<List<ChunkPos>> {
        private Supplier<CompletableFuture<List<ChunkPos>>> find;

        public Places(Supplier<CompletableFuture<List<ChunkPos>>> find) {
            this.find = find;
        }

        public void start() {
            Supplier<CompletableFuture<List<ChunkPos>>> find;
            synchronized (this) {
                find = this.find;
                this.find = null;
            }
            if (find == null) return;
            try {
                find.get().whenComplete((places, failed) -> {
                    if (failed != null) completeExceptionally(failed);
                    else complete(places);
                });
            } catch (Throwable t) {
                completeExceptionally(t);
            }
        }

        @Override
        public List<ChunkPos> join() {
            start();
            return super.join();
        }
    }
}
