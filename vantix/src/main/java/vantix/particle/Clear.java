package vantix.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import vantix.speed.StateNotes;

/**
 * Most particles fly through plain air. The game still collects the shapes of all blocks around each of them every tick. Here
 * the blocks on the way are looked at first, and with nothing there to bump into the particle just moves.
 */
public final class Clear {
    /** How far the game looks past the edges of a box, and more. */
    private static final double EDGE = 1.0E-6;

    private Clear() {}

    /** Whether there is surely nothing on this way. False when it isn't clear at a glance, and then the game works it out. */
    public static boolean way(ClientLevel level, AABB box, double x, double y, double z) {
        if (level.isDebug()) return false;
        // blocks the particle can be in on its way
        int x0 = Mth.floor(box.minX + Math.min(x, 0) - EDGE), x1 = Mth.floor(box.maxX + Math.max(x, 0) + EDGE);
        int y0 = Mth.floor(box.minY + Math.min(y, 0) - EDGE), y1 = Mth.floor(box.maxY + Math.max(y, 0) + EDGE);
        int z0 = Mth.floor(box.minZ + Math.min(z, 0) - EDGE), z1 = Mth.floor(box.maxZ + Math.max(z, 0) + EDGE);
        if (x1 - x0 > 4 || y1 - y0 > 4 || z1 - z0 > 4) return false;
        // and one more on each side, for fences and the like that reach out of their own block
        for (int cx = x0 - 1 >> 4; cx <= x1 + 1 >> 4; cx++) {
            for (int cz = z0 - 1 >> 4; cz <= z1 + 1 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) return false;
                for (int cy = y0 - 1 >> 4; cy <= y1 + 1 >> 4; cy++) {
                    int at = chunk.getSectionIndexFromSectionY(cy);
                    if (at < 0 || at >= chunk.getSectionsCount()) continue; // nothing above and below the world
                    LevelChunkSection section = chunk.getSection(at);
                    if (section.hasOnlyAir()) continue;
                    int fromX = Math.max(x0 - 1, cx << 4), toX = Math.min(x1 + 1, (cx << 4) + 15);
                    int fromY = Math.max(y0 - 1, cy << 4), toY = Math.min(y1 + 1, (cy << 4) + 15);
                    int fromZ = Math.max(z0 - 1, cz << 4), toZ = Math.min(z1 + 1, (cz << 4) + 15);
                    for (int by = fromY; by <= toY; by++) {
                        boolean outsideY = by < y0 || by > y1;
                        for (int bz = fromZ; bz <= toZ; bz++) {
                            boolean outsideZ = outsideY || bz < z0 || bz > z1;
                            for (int bx = fromX; bx <= toX; bx++) {
                                BlockState state = section.getBlockState(bx & 15, by & 15, bz & 15);
                                if (state.isAir()) continue;
                                int notes = StateNotes.of(state);
                                if ((notes & StateNotes.REACHING) != 0 || !(outsideZ || bx < x0 || bx > x1) && (notes & StateNotes.OPEN) == 0) return false;
                            }
                        }
                    }
                }
            }
        }
        return true;
    }
}
