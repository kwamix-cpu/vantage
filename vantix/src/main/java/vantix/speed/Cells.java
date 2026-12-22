package vantix.speed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Walks over the blocks a box touches, in the game's order (x, then y, then z). The game looks at one block more on every
 * side, for fences and other blocks that reach outside their own; here that ring is left out where the chunk has none of
 * those, and so is every part of a chunk that is only air.
 */
public final class Cells {
    /** More than this many chunk parts is left to the game. */
    private static final int MOST = 64;

    private final CollisionGetter level;
    private final CollisionContext who;
    private final AABB box;
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    private final LevelChunkSection[] parts;
    private final int sx, sy, sz, nx, ny;
    /** The blocks to look at, and those of the ring around the box. */
    private final int x0, y0, z0, x1, y1, z1, rx0, ry0, rz0, rx1, ry1, rz1;
    private int x, y, z;
    private @Nullable VoxelShape shape;

    private Cells(CollisionGetter level, CollisionContext who, AABB box, LevelChunkSection[] parts, int sx, int sy, int sz, int nx, int ny, boolean ring) {
        this.level = level;
        this.who = who;
        this.box = box;
        this.parts = parts;
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.nx = nx;
        this.ny = ny;
        rx0 = Mth.floor(box.minX - 1.0E-7) - 1;
        rx1 = Mth.floor(box.maxX + 1.0E-7) + 1;
        ry0 = Mth.floor(box.minY - 1.0E-7) - 1;
        ry1 = Mth.floor(box.maxY + 1.0E-7) + 1;
        rz0 = Mth.floor(box.minZ - 1.0E-7) - 1;
        rz1 = Mth.floor(box.maxZ + 1.0E-7) + 1;
        int in = ring ? 0 : 1;
        x0 = rx0 + in;
        x1 = rx1 - in;
        y0 = ry0 + in;
        y1 = ry1 - in;
        z0 = rz0 + in;
        z1 = rz1 - in;
        x = x0 - 1;
        y = y0;
        z = z0;
    }

    private static final LevelChunkSection[] NONE = {};

    /** Null when the game has to do it itself: it isn't a normal world, or the box is huge. */
    public static @Nullable Cells of(CollisionGetter getter, CollisionContext who, AABB box) {
        if (!(getter instanceof Level level) || level.isDebug()) return null;
        int sx = SectionPos.blockToSectionCoord(Mth.floor(box.minX - 1.0E-7) - 1), ex = SectionPos.blockToSectionCoord(Mth.floor(box.maxX + 1.0E-7) + 1);
        int sy = SectionPos.blockToSectionCoord(Mth.floor(box.minY - 1.0E-7) - 1), ey = SectionPos.blockToSectionCoord(Mth.floor(box.maxY + 1.0E-7) + 1);
        int sz = SectionPos.blockToSectionCoord(Mth.floor(box.minZ - 1.0E-7) - 1), ez = SectionPos.blockToSectionCoord(Mth.floor(box.maxZ + 1.0E-7) + 1);
        int nx = ex - sx + 1, ny = ey - sy + 1, nz = ez - sz + 1;
        if (nx <= 0 || ny <= 0 || nz <= 0 || (long) nx * nz > MOST || (long) nx * ny * nz > MOST) return null;
        int low = level.getMinSectionY(), count = level.getSectionsCount();
        LevelChunkSection[] parts = null;
        boolean ring = false;
        for (int cz = 0; cz < nz; cz++) {
            for (int cx = 0; cx < nx; cx++) {
                BlockGetter got = level.getChunkForCollisions(sx + cx, sz + cz);
                if (got == null) continue;
                if (!(got instanceof LevelChunk chunk)) return null;
                LevelChunkSection[] all = chunk.getSections();
                for (int cy = 0; cy < ny; cy++) {
                    int i = sy + cy - low;
                    if (i < 0 || i >= count) continue;
                    LevelChunkSection s = all[i];
                    if (s.hasOnlyAir()) continue;
                    if (parts == null) parts = new LevelChunkSection[nx * ny * nz];
                    parts[(cz * ny + cy) * nx + cx] = s;
                    ring |= ((SectionNotes) s).vantix$reaching();
                }
            }
        }
        return new Cells(getter, who, box, parts == null ? NONE : parts, sx, sy, sz, nx, ny, ring);
    }

    /** Goes to the next block the box touches. */
    public boolean next() {
        if (parts.length == 0) return false;
        while (true) {
            if (++x > x1) {
                x = x0;
                if (++y > y1) {
                    y = y0;
                    if (++z > z1) {
                        z = z1;
                        y = y1;
                        x = x1;
                        return false;
                    }
                }
            }
            LevelChunkSection s = parts[(((z >> 4) - sz) * ny + (y >> 4) - sy) * nx + (x >> 4) - sx];
            if (s == null) {
                // on to the block before the next part
                x |= 15;
                continue;
            }
            BlockState state = s.getBlockState(x & 15, y & 15, z & 15);
            int notes = StateNotes.of(state);
            if ((notes & StateNotes.OPEN) != 0) continue;
            int edge = (x == rx0 || x == rx1 ? 1 : 0) + (y == ry0 || y == ry1 ? 1 : 0) + (z == rz0 || z == rz1 ? 1 : 0);
            if (edge != 0 && (edge == 3 || (edge == 1 ? !state.hasLargeCollisionShape() : !state.is(Blocks.MOVING_PISTON)))) continue;
            if ((notes & StateNotes.FULL) != 0) {
                if (!box.intersects(x, y, z, x + 1.0, y + 1.0, z + 1.0)) continue;
                at.set(x, y, z);
                shape = Shapes.block();
                return true;
            }
            VoxelShape here = who.getCollisionShape(state, level, at.set(x, y, z));
            if (here == Shapes.block() ? box.intersects(x, y, z, x + 1.0, y + 1.0, z + 1.0) : !here.isEmpty() && Touch.touches(here, x, y, z, box)) {
                shape = here;
                return true;
            }
        }
    }

    public int x() { return x; }

    public int y() { return y; }

    public int z() { return z; }

    public BlockPos.MutableBlockPos pos() { return at; }

    /** The block's shape, where the block is at 0, 0, 0. */
    public VoxelShape shape() { return shape; }
}
