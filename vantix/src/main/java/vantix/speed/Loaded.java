package vantix.speed;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/** Chunks that are there already. Asking the game for one that's still loading makes the whole world wait for it. */
public final class Loaded {
    private Loaded() {}

    /** Whether this only holds for a world of our own, on its own thread; elsewhere the game's way doesn't wait either. */
    public static boolean knows(LevelReader level) { return level instanceof ServerLevel s && s.getServer().isSameThread(); }

    public static @Nullable LevelChunk chunk(LevelReader level, int x, int z) { return ((ServerLevel) level).getChunkSource().getChunkNow(x, z); }

    public static boolean at(LevelReader level, BlockPos at) { return !knows(level) || chunk(level, at.getX() >> 4, at.getZ() >> 4) != null; }
}
