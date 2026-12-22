package vantix.world.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BlockColumn;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Arrays;
import java.util.function.Predicate;

/** Makes the surface of one chunk (grass, sand, deepslate, bedrock) with the plans of its biomes. */
public abstract class SurfaceBuild implements BlockColumn {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), OUTSIDE = Blocks.VOID_AIR.defaultBlockState();

    private static final Predicate<BlockState> FLOOR = Heightmap.Types.OCEAN_FLOOR_WG.isOpaque();

    private final Plans plans;
    protected final ChunkAccess chunk;
    protected final BiomeCells biomes;
    private final int minY, height, genMin, genMax;
    private final LevelChunkSection[] sections;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private int x, z;
    /** The column that's being worked on, from one below the lowest block up. */
    private final BlockState[] column;

    /** The plans used so far, with how deep "deep" is in the column of each. */
    private Plans.Plan[] used = new Plans.Plan[4];
    private int[] floors = new int[4], ceilings = new int[4], columns = new int[4];
    private int now = -1;
    /** The last two blocks that {@link #put} could change without the height maps. */
    private BlockState lastOld, lastState;

    protected SurfaceBuild(Plans plans, ChunkAccess chunk, BiomeCells biomes) {
        this.plans = plans;
        this.chunk = chunk;
        this.biomes = biomes;
        minY = chunk.getMinY();
        height = chunk.getHeight();
        sections = chunk.getSections();
        LevelHeightAccessor gen = chunk.getHeightAccessorForGeneration();
        genMin = gen.getMinY();
        genMax = gen.getMaxY();
        column = new BlockState[height + 2];
    }

    /** The answer of a check for the block that {@link #block} was last told about. */
    protected abstract boolean check(int check);

    protected abstract BlockState rule(int rule, int x, int y, int z);

    /** Up to how many blocks from the open space a depth check still says yes in this column. */
    protected abstract int limit(int check);

    protected abstract boolean ceiling(int check);

    protected abstract void column(int x, int z);

    protected abstract void block(int above, int below, int water, int x, int y, int z);

    /** Whether the rules are asked about this block; it's never air or a fluid. */
    protected abstract boolean covers(BlockState state);

    protected abstract void badlands(int x, int z, int top);

    protected abstract void icebergs(Holder<Biome> biome, int x, int z, int top);

    /** @param flat whether the biome that decides about badlands and icebergs is the one at height 0 */
    public final void run(boolean flat) {
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                x = minX + i;
                z = minZ + j;
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, i, j) + 1;
                Holder<Biome> biome = biomes.at(x, flat ? 0 : top, z);
                if (biome.is(Biomes.ERODED_BADLANDS)) badlands(x, z, top);
                column(x, z);
                dress(i, j, chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, i, j) + 1, (i << 4 | j) + 1);
                if (biome.is(Biomes.FROZEN_OCEAN) || biome.is(Biomes.DEEP_FROZEN_OCEAN)) icebergs(biome, x, z, top);
            }
        }
    }

    private void dress(int i, int j, int from, int id) {
        read(i, j, from);
        BlockState[] column = this.column;
        int low = minY - 1, above = 0, water = Integer.MIN_VALUE, ground = Integer.MAX_VALUE;
        for (int y = from; y >= minY; y--) {
            BlockState old = column[y - low];
            if (old.isAir()) {
                above = 0;
                water = Integer.MIN_VALUE;
                continue;
            }
            if (!old.getFluidState().isEmpty()) {
                if (water == Integer.MIN_VALUE) water = y + 1;
                continue;
            }
            if (ground >= y) {
                ground = DimensionType.WAY_BELOW_MIN_Y;
                BlockState last = old;
                for (int k = y - 1; k >= low; k--) {
                    BlockState next = column[k - low];
                    if (next == last) continue;
                    last = next;
                    if (next.isAir() || !next.getFluidState().isEmpty()) {
                        ground = k + 1;
                        break;
                    }
                }
            }
            above++;
            if (!covers(old) || y > genMax || y < genMin) continue;
            int below = y - ground + 1;
            Plans.Plan plan = plan(biomes.at(x, y, z), id);
            int h = y - plans.minY;
            Plans.Node node = h < 0 || h >= plans.height ? plan.outside : (above > floors[now] && below > ceilings[now] ? plan.deep : plan.all)[h];
            if (node == Plans.NOTHING) continue;
            BlockState state = Plans.always(node);
            if (state == null) {
                block(above, below, water, x, y, z);
                state = node.at(this, x, y, z);
            }
            if (state != null && state != old) put(y, old, state);
        }
    }

    private void read(int i, int j, int from) {
        BlockState[] column = this.column;
        int low = minY - 1;
        column[0] = OUTSIDE;
        int y = from;
        if (y >= minY + height) {
            column[height + 1] = OUTSIDE;
            y = minY + height - 1;
        }
        while (y >= minY) {
            LevelChunkSection s = sections[y - minY >> 4];
            int bottom = y & ~15;
            if (s.hasOnlyAir()) Arrays.fill(column, bottom - low, y - low + 1, AIR);
            else for (int k = y; k >= bottom; k--) column[k - low] = s.getBlockState(i, k & 15, j);
            y = bottom - 1;
        }
    }

    private Plans.Plan plan(Holder<Biome> biome, int id) {
        Plans.Plan plan = plans.plan(biome);
        int n = now;
        if (n < 0 || used[n] != plan) {
            for (n = 0; n < used.length && used[n] != null && used[n] != plan; n++) ;
            if (n == used.length) {
                used = Arrays.copyOf(used, n * 2);
                floors = Arrays.copyOf(floors, n * 2);
                ceilings = Arrays.copyOf(ceilings, n * 2);
                columns = Arrays.copyOf(columns, n * 2);
            }
            used[n] = plan;
            now = n;
        }
        if (columns[n] != id) {
            columns[n] = id;
            int floor = 0, ceiling = 0;
            for (int c : plan.depths) {
                if (ceiling(c)) ceiling = Math.max(ceiling, limit(c));
                else floor = Math.max(floor, limit(c));
            }
            floors[n] = floor;
            ceilings[n] = ceiling;
        }
        return plan;
    }

    /** Replaces a solid block. The height maps only need to know when the new one could let something through. */
    private void put(int y, BlockState old, BlockState state) {
        if (state == lastState && old == lastOld || !state.isAir() && state.getFluidState().isEmpty() && FLOOR.test(state) && FLOOR.test(old)) {
            lastState = state;
            lastOld = old;
            sections[y - minY >> 4].setBlockState(x & 15, y & 15, z & 15, state, false);
        } else setBlock(y, state);
    }

    @Override
    public final BlockState getBlock(int y) { return chunk.getBlockState(pos.set(x, y, z)); }

    @Override
    public final void setBlock(int y, BlockState state) {
        if (y < genMin || y > genMax) return;
        chunk.setBlockState(pos.set(x, y, z), state);
        if (!state.getFluidState().isEmpty()) marked(pos);
    }

    protected abstract void marked(BlockPos pos);
}
