package vantix.speed;

import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Looks at many blocks close to each other, and holds on to the chunk it's in while doing so. For one short piece of work. */
public final class Peek {
    public static final BlockState AIR = Blocks.AIR.defaultBlockState(), OUTSIDE = Blocks.VOID_AIR.defaultBlockState();

    private final Level level;
    private final int low;
    private int cx = Integer.MIN_VALUE, cz;
    private LevelChunkSection[] parts;
    private LevelChunk chunk;

    /** Not for the debug world, see {@link #works}. */
    public Peek(Level level) {
        this.level = level;
        this.low = level.getMinSectionY();
    }

    public static boolean works(Object level) { return level instanceof Level l && !l.isDebug(); }

    /** The same as asking the world for the block there. */
    public BlockState at(int x, int y, int z) {
        int i = (y >> 4) - low;
        if (x >> 4 != cx || z >> 4 != cz) move(x >> 4, z >> 4, i);
        LevelChunkSection[] p = parts;
        if (p == null || i < 0 || i >= p.length) return OUTSIDE;
        LevelChunkSection s = p[i];
        return s.hasOnlyAir() ? AIR : s.getBlockState(x & 15, y & 15, z & 15);
    }

    private void move(int x, int z, int i) {
        // too high or low isn't in any chunk, and the game doesn't load one for it
        if (i < 0 || i >= level.getSectionsCount() || !ChunkPos.isValid(x, z)) {
            cx = Integer.MIN_VALUE;
            parts = null;
            return;
        }
        cx = x;
        cz = z;
        chunk = level.getChunk(x, z);
        parts = chunk.getSections();
    }
}
