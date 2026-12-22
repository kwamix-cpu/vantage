package vantix.speed;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

/** Whether all blocks in a place are air or blocks that do nothing to entities in them. */
public final class Quiet {
    private Quiet() {}

    /** The box, and where it was before it moved by the opposite of dx, dy and dz. */
    public static boolean between(Level level, AABB box, double dx, double dy, double dz) {
        if (level.isDebug()) return false;
        int x0 = Mth.floor(box.minX + Math.min(dx, 0)), x1 = Mth.floor(box.maxX + Math.max(dx, 0));
        int y0 = Mth.floor(box.minY + Math.min(dy, 0)), y1 = Mth.floor(box.maxY + Math.max(dy, 0));
        int z0 = Mth.floor(box.minZ + Math.min(dz, 0)), z1 = Mth.floor(box.maxZ + Math.max(dz, 0));
        if ((long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > 64) return false;
        int low = level.getMinSectionY();
        for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
            for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
                if (!(level.getChunkForCollisions(cx, cz) instanceof LevelChunk chunk)) return false;
                LevelChunkSection[] all = chunk.getSections();
                for (int cy = y0 >> 4; cy <= y1 >> 4; cy++) {
                    int i = cy - low;
                    if (i < 0 || i >= all.length || all[i].hasOnlyAir()) continue;
                    LevelChunkSection s = all[i];
                    for (int y = Math.max(y0, cy << 4), ye = Math.min(y1, (cy << 4) + 15); y <= ye; y++) {
                        for (int z = Math.max(z0, cz << 4), ze = Math.min(z1, (cz << 4) + 15); z <= ze; z++) {
                            for (int x = Math.max(x0, cx << 4), xe = Math.min(x1, (cx << 4) + 15); x <= xe; x++) {
                                if (!StateNotes.quiet(s.getBlockState(x & 15, y & 15, z & 15))) return false;
                            }
                        }
                    }
                }
            }
        }
        return true;
    }
}
