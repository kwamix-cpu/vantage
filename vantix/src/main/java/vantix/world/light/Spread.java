package vantix.world.light;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.lighting.SkyLightEngine;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Spreads light from block to block with the same rules as the game, so it ends up the same. The game looks up the section
 * of every block it touches several times over. Here the sections stay open while light moves through them.
 */
public final class Spread {
    private static final Direction[] WAYS = Direction.values();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), BEDROCK = Blocks.BEDROCK.defaultBlockState();
    private static final int ALL_WAYS = 63 << 4, EMPTY = 1 << 10, EMITS = 1 << 11;
    private static final int OPEN = 1 << 10;

    /** One section that is open: its light, and its blocks. */
    private static final class Open {
        final long key;
        final int time;
        DataLayer light;
        /** Whether {@link #light} is our own copy that can be written to. */
        boolean ours;
        /** The groups of neighbours that already know this section changed, a bit for each part of the section. */
        int told;
        LevelChunkSection blocks;
        /** The only block there is, when nothing needs to be looked up. */
        BlockState only;
        LightChunk slow;
        /** Whether any of the blocks may give light: 1 yes, 0 no, -1 not looked at yet. */
        int glows = -1;

        Open(long key, int time) { this.key = key; this.time = time; }

        int level(int at) {
            byte[] d = light.data;
            return d == null ? light.defaultValue : d[at >> 1] >> ((at & 1) << 2) & 15;
        }
    }

    /** Fewer blocks than this are done by one core. */
    private static final int WORTH_IT = 200;

    private final LightEngine<?, ?> engine;
    private final LayerLightSectionStorage<?> storage;
    private final SkyLightEngine sky;
    private final boolean debugWorld;
    public final Waiting up = new Waiting(), down = new Waiting();
    private final Worker[] workers = new Worker[Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() - 1))];
    /** The worker that the game's own code is running for. It and all of {@link #storage} are guarded by the storage. */
    private Worker calling;

    public Spread(LightEngine<?, ?> engine) {
        this.engine = engine;
        storage = engine.storage;
        sky = engine instanceof SkyLightEngine s ? s : null;
        debugWorld = engine.chunkSource.getLevel() instanceof Level l && l.isDebug();
        for (int i = 0; i < workers.length; i++) workers[i] = new Worker();
    }

    /** The game has another block for the light to go up from. */
    public void addUp(long node, long entry) { add(up, node, entry); }

    public void addDown(long node, long entry) { add(down, node, entry); }

    private void add(Waiting to, long node, long entry) {
        if (calling != null) calling.next.add(BlockPos.getX(node), BlockPos.getY(node), BlockPos.getZ(node), (int) entry);
        else to.add(node, entry);
    }

    /** Closes all sections, so nothing of the world is kept while there's no light to spread. */
    public void close() { for (Worker w : workers) w.close(); }

    public int increase() { return run(up, true); }

    public int decrease() {
        int count = run(down, false);
        for (Worker w : workers) {
            for (int i = 0; i < w.again.size(); i += 2) up.add(w.again.getLong(i), w.again.getLong(i + 1));
            w.again.clear();
        }
        return count;
    }

    private int run(Waiting from, boolean raise) {
        if (from.isEmpty()) return 0;
        boolean many = from.size() >= WORTH_IT;
        for (Worker w : workers) w.count = 0;
        for (List<LongArrayList> group : from.take()) {
            // the last group may have left a section with another worker's copy of its light
            for (Worker w : workers) w.now++;
            if (many && group.size() > 1) share(group, raise);
            else for (LongArrayList area : group) workers[0].area(area, raise);
        }
        int count = 0;
        for (Worker w : workers) count += w.count;
        return count;
    }

    /** Works through areas that don't touch each other with several cores, as far as those have time. */
    private void share(List<LongArrayList> areas, boolean raise) {
        AtomicInteger next = new AtomicInteger(), left = new AtomicInteger(areas.size());
        CompletableFuture<Void> done = new CompletableFuture<>();
        for (int i = 1; i < Math.min(workers.length, areas.size()); i++) {
            Worker w = workers[i];
            Util.backgroundExecutor().execute(() -> work(w, areas, raise, next, left, done));
        }
        work(workers[0], areas, raise, next, left, done);
        // only for areas that another core is in the middle of
        done.join();
    }

    private static void work(Worker w, List<LongArrayList> areas, boolean raise, AtomicInteger next, AtomicInteger left, CompletableFuture<Void> done) {
        // a worker that starts late finds nothing left and leaves the worker's things alone
        for (int i; (i = next.getAndIncrement()) < areas.size(); ) {
            try {
                w.area(areas.get(i), raise);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
            if (left.decrementAndGet() == 0) done.complete(null);
        }
    }

    private static int side(int i) { return i == 0 ? 0 : i == 15 ? 2 : 1; }

    private static boolean empty(BlockState s) { return !s.canOcclude() || !s.useShapeForLightOcclusion(); }

    private static int at(int x, int y, int z) { return (y & 15) << 8 | (z & 15) << 4 | x & 15; }

    private static boolean edge(int x, int z) {
        x &= 15;
        z &= 15;
        return x == 0 || x == 15 || z == 0 || z == 15;
    }

    /** One core's part of the work, with the sections it has open. */
    private final class Worker {
        private final Open[] open = new Open[OPEN];
        /** Sections opened before this moment may have been changed by the game itself. */
        private int now;
        private int count;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private final Bright next = new Bright();
        /** Brighter blocks found while light went away, which it comes back from afterwards. */
        private final LongArrayList again = new LongArrayList();

        void close() {
            Arrays.fill(open, null);
            next.rest();
            again.trim(1 << 12);
        }

        void area(LongArrayList blocks, boolean raise) {
            next.base(BlockPos.getX(blocks.getLong(0)), BlockPos.getZ(blocks.getLong(0)));
            for (int i = 0; i < blocks.size(); i += 2) {
                long node = blocks.getLong(i);
                next.add(BlockPos.getX(node), BlockPos.getY(node), BlockPos.getZ(node), (int) blocks.getLong(i + 1));
            }
            for (; next.next(); count++) {
                if (raise) increase(next.x, next.y, next.z, next.entry);
                else decrease(next.x, next.y, next.z, next.entry);
            }
        }

        private Open open(int sx, int sy, int sz) {
            int i = (sx & 15) << 6 | (sz & 15) << 2 | sy & 3;
            long key = SectionPos.asLong(sx, sy, sz);
            Open o = open[i];
            return o != null && o.key == key && o.time == now ? o : (open[i] = make(key, sx, sy, sz));
        }

        private Open make(long key, int sx, int sy, int sz) {
            Open o = new Open(key, now);
            LightChunk chunk;
            synchronized (storage) {
                o.light = storage.updatingSectionData.getLayer(key);
                if (o.light == null) return o;
                chunk = engine.getChunk(sx, sz);
            }
            if (chunk == null) o.only = BEDROCK;
            else if (debugWorld || !(chunk instanceof ChunkAccess c)) o.slow = chunk;
            else {
                int i = c.getSectionIndexFromSectionY(sy);
                if (i < 0 || i >= c.getSectionsCount()) o.only = AIR;
                else {
                    o.blocks = c.getSection(i);
                    if (o.blocks.hasOnlyAir()) o.only = AIR;
                }
            }
            return o;
        }

        /** The light a block gives by itself. */
        private int glow(Open o, int x, int y, int z) {
            if (o.glows < 0) o.glows = o.only != null ? o.only.getLightEmission() : o.blocks == null || o.blocks.maybeHas(b -> b.getLightEmission() > 0) ? 1 : 0;
            return o.glows == 0 ? 0 : state(o, x, y, z).getLightEmission();
        }

        private BlockState state(Open o, int x, int y, int z) {
            if (o.only != null) return o.only;
            if (o.blocks != null) return o.blocks.getBlockState(x & 15, y & 15, z & 15);
            return o.slow.getBlockState(pos.set(x, y, z));
        }

        private void set(Open o, int x, int y, int z, int at, int level) {
            if (!o.ours) {
                synchronized (storage) {
                    if (storage.changedSections.add(o.key)) o.light = storage.updatingSectionData.copyDataLayer(o.key);
                }
                o.ours = true;
            }
            DataLayer light = o.light;
            byte[] d = light.data;
            if (d == null) d = light.getData();
            int i = at >> 1, shift = (at & 1) << 2;
            d[i] = (byte) (d[i] & ~(15 << shift) | level << shift);
            // the sections around it are told as well when it's at the edge
            int side = side(x & 15) * 9 + side(y & 15) * 3 + side(z & 15);
            if ((o.told >> side & 1) == 0) {
                o.told |= 1 << side;
                synchronized (storage) {
                    SectionPos.aroundAndAtBlockPos(BlockPos.asLong(x, y, z), storage.sectionsAffectedByLightUpdates::add);
                }
            }
        }

        private void increase(int x, int y, int z, int entry) {
            Open here = open(x >> 4, y >> 4, z >> 4);
            if (here.light == null) return;
            int at = at(x, y, z), target = entry & 15, level = here.level(at);
            if ((entry & EMITS) != 0 && level < target) {
                set(here, x, y, z, at, target);
                level = target;
            }
            if (level == target) increase(here, x, y, z, entry, level);
        }

        private void increase(Open here, int x, int y, int z, int entry, int level) {
            BlockState state = null;
            int below = sky != null && (y & 15) == 0 && edge(x, z) ? emptyBelow(x, y, z) : 0;
            for (int w = 0; w < 6; w++) {
                if ((entry >> 4 + w & 1) == 0) continue;
                Direction way = WAYS[w];
                int nx = x + way.getStepX(), ny = y + way.getStepY(), nz = z + way.getStepZ();
                Open o = ((nx ^ x | ny ^ y | nz ^ z) & ~15) == 0 ? here : open(nx >> 4, ny >> 4, nz >> 4);
                if (o.light == null) continue;
                int at = at(nx, ny, nz), old = o.level(at);
                if (level - 1 <= old) continue;
                BlockState to = state(o, nx, ny, nz);
                int dim = level - engine.getOpacity(to);
                if (dim <= old) continue;
                if (state == null) state = (entry & EMPTY) != 0 ? AIR : state(here, x, y, z);
                boolean empty = empty(to);
                if (!(empty && empty(state)) && engine.shapeOccludes(state, to, way)) continue;
                set(o, nx, ny, nz, at, dim);
                if (dim > 1) next.add(nx, ny, nz, ALL_WAYS & ~(1 << 4 + (w ^ 1)) | (empty ? EMPTY : 0) | dim);
                if (below != 0) here = below(nx, ny, nz, way, dim, true, below, x, y, z);
            }
        }

        private void decrease(int x, int y, int z, int entry) {
            int level = entry & 15;
            Open here = open(x >> 4, y >> 4, z >> 4);
            int below = sky != null && (y & 15) == 0 && edge(x, z) ? emptyBelow(x, y, z) : 0;
            for (int w = 0; w < 6; w++) {
                if ((entry >> 4 + w & 1) == 0) continue;
                Direction way = WAYS[w];
                int nx = x + way.getStepX(), ny = y + way.getStepY(), nz = z + way.getStepZ();
                Open o = ((nx ^ x | ny ^ y | nz ^ z) & ~15) == 0 ? here : open(nx >> 4, ny >> 4, nz >> 4);
                if (o.light == null) continue;
                int at = at(nx, ny, nz), old = o.level(at);
                if (old == 0) continue;
                int back = 1 << 4 + (w ^ 1);
                if (old > level - 1) {
                    again(nx, ny, nz, back | old);
                    continue;
                }
                if (sky != null) {
                    set(o, nx, ny, nz, at, 0);
                    next.add(nx, ny, nz, ALL_WAYS & ~back | old);
                    if (below != 0) here = below(nx, ny, nz, way, old, false, below, x, y, z);
                    continue;
                }
                int glow = glow(o, nx, ny, nz);
                if (glow > 0 && !on(o.key)) glow = 0;
                set(o, nx, ny, nz, at, 0);
                if (glow < old) next.add(nx, ny, nz, ALL_WAYS & ~back | old);
                if (glow > 0) again(nx, ny, nz, ALL_WAYS | EMITS | (empty(state(o, nx, ny, nz)) ? EMPTY : 0) | glow);
            }
        }

        private void again(int x, int y, int z, int entry) {
            again.add(BlockPos.asLong(x, y, z));
            again.add(entry);
        }

        private boolean on(long section) {
            synchronized (storage) {
                return storage.lightOnInSection(section);
            }
        }

        private int emptyBelow(int x, int y, int z) {
            synchronized (storage) {
                return sky.countEmptySectionsBelowIfAtBorder(BlockPos.asLong(x, y, z));
            }
        }

        /** Sky light that came in above sections without any light goes straight down past them, which the game does itself. */
        private Open below(int nx, int ny, int nz, Direction way, int level, boolean raise, int sections, int x, int y, int z) {
            synchronized (storage) {
                calling = this;
                try {
                    sky.propagateFromEmptySections(BlockPos.asLong(nx, ny, nz), way, level, raise, sections);
                } finally {
                    calling = null;
                }
            }
            now++;
            return open(x >> 4, y >> 4, z >> 4);
        }
    }
}
