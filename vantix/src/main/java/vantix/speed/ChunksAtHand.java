package vantix.speed;

import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

public interface ChunksAtHand {
    /** A loaded chunk that was asked for before in this tick, or null. */
    @Nullable LevelChunk vantix$at(int x, int z);
}
