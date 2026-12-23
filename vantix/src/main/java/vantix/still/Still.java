package vantix.still;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BedRenderState;
import net.minecraft.client.renderer.blockentity.state.BellRenderState;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.blockentity.state.CopperGolemStatueRenderState;
import net.minecraft.client.renderer.blockentity.state.DecoratedPotRenderState;
import net.minecraft.client.renderer.blockentity.state.ShulkerBoxRenderState;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.client.renderer.blockentity.state.SkullBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import vantix.compat.StillGpu;
import vantix.config.Prefs;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Still blocks (1.3.14-beta.9): the game works out every chest, sign, bed, shulker box, pot, bell and head again for each
 * frame, though almost none of them move. Vantix draws the ones that stand still into one buffer per 16-block section and
 * keeps it on the graphics card. A section goes back to the game's own way as soon as a block, light, sign or lid in it
 * changes, and gets a new buffer once it has been quiet for half a second.
 */
public final class Still {
    private Still() {}

    /** On every block entity: the buffer it is in, if any. */
    public interface Holder {
        @Nullable Mesh vantix$mesh();
        void vantix$mesh(@Nullable Mesh mesh);
    }

    /** The still blocks of one section on the graphics card. */
    public static final class Mesh {
        public final double x, y, z;
        public final List<StillGpu.Part> parts;
        private boolean alive = true, shown;
        private long frame = -1;
        private int seen;

        Mesh(long key, List<StillGpu.Part> parts) {
            x = SectionPos.sectionToBlockCoord(SectionPos.x(key));
            y = SectionPos.sectionToBlockCoord(SectionPos.y(key));
            z = SectionPos.sectionToBlockCoord(SectionPos.z(key));
            this.parts = parts;
        }

        private void close() {
            alive = false;
            for (StillGpu.Part p : parts) p.close();
        }
    }

    private static final class Section {
        final long key;
        @Nullable Mesh mesh;
        int changed, seen, again;
        boolean queued;

        Section(long key) { this.key = key; }
    }

    /** Ticks without a change before a section gets a buffer. */
    private static final int QUIET = 10;
    /** The most time a frame spends on new buffers, in nanoseconds; at least one section is always done. */
    private static final long BUDGET = 1_500_000;

    private static final Mesh NEVER = new Mesh(0, List.of());
    private static final Long2ObjectOpenHashMap<Section> SECTIONS = new Long2ObjectOpenHashMap<>();
    private static final ArrayDeque<Section> QUEUE = new ArrayDeque<>();
    private static final List<Mesh> VISIBLE = new ArrayList<>();
    private static Object level;
    private static int ticks;
    private static long frame;
    private static boolean broken, shaders, ready;

    static { NEVER.alive = false; }

    public static boolean on() { return !broken && !shaders && Prefs.Performance.STILL.on(); }

    /** True when this block entity is already in a buffer, so the game has nothing to do for it this frame. */
    public static boolean covers(BlockEntity be) {
        Mesh mesh = ((Holder) be).vantix$mesh();
        if (mesh == null || !mesh.alive || !on()) return false;
        if (mesh.frame != frame) {
            mesh.frame = frame;
            mesh.seen = ticks;
            mesh.shown = vantix.perf.Performance.sectionInRange(mesh.x + 8, mesh.y + 8, mesh.z + 8);
            if (mesh.shown) VISIBLE.add(mesh);
        }
        return true;
    }

    /** The game is about to draw this one itself: from now on it's a candidate, if it stands still. */
    public static void drawnByGame(BlockEntity be, BlockEntityRenderState state) {
        if (!on() || ((Holder) be).vantix$mesh() == NEVER || !still(state)) return;
        BlockPos p = be.getBlockPos();
        long key = SectionPos.asLong(p.getX() >> 4, p.getY() >> 4, p.getZ() >> 4);
        Section s = SECTIONS.get(key);
        if (s == null) {
            SECTIONS.put(key, s = new Section(key));
            s.changed = ticks;
        }
        queue(s);
    }

    private static void queue(Section s) {
        s.seen = ticks;
        if (s.queued) return;
        s.queued = true;
        QUEUE.add(s);
    }

    /** Nothing about it depends on the time or on where you stand. */
    private static boolean still(BlockEntityRenderState state) {
        if (state.breakProgress != null) return false;
        if (state instanceof ChestRenderState s) return s.open == 0;
        if (state instanceof ShulkerBoxRenderState s) return s.progress == 0;
        if (state instanceof SignRenderState s) return plain(s.frontText) && plain(s.backText);
        if (state instanceof DecoratedPotRenderState s) return s.wobbleStyle == null || s.wobbleProgress < 0 || s.wobbleProgress > 1;
        if (state instanceof BellRenderState s) return s.shakeDirection == null;
        if (state instanceof SkullBlockRenderState s)
            return s.animationProgress == 0 || s.skullType != SkullBlock.Types.DRAGON && s.skullType != SkullBlock.Types.PIGLIN;
        return state instanceof BedRenderState || state instanceof CopperGolemStatueRenderState;
    }

    /** Glowing text has an outline that goes away with distance. */
    private static boolean plain(@Nullable SignText text) { return text == null || !text.hasGlowingText(); }

    // ------------------------------------------------------------------ changes

    /** A block, its light or its data changed somewhere in this section. */
    public static void changed(int x, int y, int z) {
        vantix.draw.Lit.Changes.add();
        if (SECTIONS.isEmpty()) return;
        Section s = SECTIONS.get(SectionPos.asLong(x, y, z));
        if (s == null) return;
        s.changed = ticks;
        drop(s);
    }

    /** The same for a block, and for the sections it touches: the other half of a chest can be in the next one. */
    public static void changedAt(BlockPos p) {
        vantix.draw.Lit.Changes.add();
        if (SECTIONS.isEmpty()) return;
        for (int x = p.getX() - 1 >> 4; x <= p.getX() + 1 >> 4; x++)
            for (int y = p.getY() - 1 >> 4; y <= p.getY() + 1 >> 4; y++)
                for (int z = p.getZ() - 1 >> 4; z <= p.getZ() + 1 >> 4; z++) changed(x, y, z);
    }

    private static void drop(Section s) {
        if (s.mesh == null) return;
        VISIBLE.remove(s.mesh);
        s.mesh.close();
        s.mesh = null;
    }

    /** Another world, or new textures and models. */
    public static void clear() {
        VISIBLE.clear();
        ready = false;
        for (Section s : SECTIONS.values()) drop(s);
        SECTIONS.clear();
        QUEUE.clear();
    }

    public static void tick() {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) {
            level = mc.level;
            clear();
        }
        if (ticks % 20 != 0) return;
        shaders = Shaders.inUse();
        if (!on()) {
            if (!SECTIONS.isEmpty()) clear();
            return;
        }
        // gone from view for a while: free its memory
        var all = SECTIONS.values().iterator();
        while (all.hasNext()) {
            Section s = all.next();
            if (s.mesh != null) s.seen = Math.max(s.seen, s.mesh.seen);
            if (ticks - s.seen > 1200) {
                drop(s);
                all.remove();
            } else if (s.again != 0 && ticks >= s.again && s.mesh != null) {
                s.again = 0;
                s.changed = ticks - QUIET;
                queue(s);
            }
        }
    }

    // ------------------------------------------------------------------ each frame

    /** Before the world is drawn, with the camera set: makes the buffers that are due and gets the visible ones ready. */
    public static void prepare() {
        frame++;
        ready = false;
        if (!on()) {
            VISIBLE.clear();
            return;
        }
        try {
            long start = System.nanoTime();
            for (int n = QUEUE.size(); n > 0; n--) {
                Section s = QUEUE.poll();
                s.queued = false;
                if (ticks - s.changed < QUIET) continue; // asked for again while it's in view
                build(s);
                if (System.nanoTime() - start > BUDGET) break;
            }
            if (VISIBLE.isEmpty()) return;
            StillGpu.prepare(VISIBLE, StillGpu.camera());
            ready = true;
        } catch (Throwable t) {
            failed(t);
        } finally {
            VISIBLE.clear();
        }
    }

    /** With the game's own solid entities. */
    public static void draw(@Nullable Object pass) {
        if (!ready) return;
        ready = false;
        try {
            StillGpu.draw(pass);
        } catch (Throwable t) {
            failed(t);
        }
    }

    /** Something doesn't work on this PC or with another mod: the game draws everything itself again. */
    private static void failed(Throwable t) {
        broken = true;
        clear();
        org.slf4j.LoggerFactory.getLogger("Vantix").error("Still blocks are off for this session", t);
    }

    private static void build(Section s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var chunk = mc.level.getChunk(SectionPos.x(s.key), SectionPos.z(s.key));
        int sy = SectionPos.y(s.key);
        List<BlockEntity> in = new ArrayList<>();
        for (BlockEntity be : chunk.getBlockEntities().values())
            if (be.getBlockPos().getY() >> 4 == sy && ((Holder) be).vantix$mesh() != NEVER) in.add(be);
        BlockPos origin = SectionPos.of(s.key).origin();
        boolean heads = false;
        try (StillGpu.Capture capture = new StillGpu.Capture()) {
            List<BlockEntity> done = new ArrayList<>(in.size());
            for (BlockEntity be : in) {
                Boolean head = add(be, origin, capture);
                if (capture.failed()) {
                    // drawn in a way that can't be kept: leave it to the game and start over without it
                    ((Holder) be).vantix$mesh(NEVER);
                    queue(s);
                    return;
                }
                if (head == null) continue;
                heads |= head;
                done.add(be);
            }
            drop(s);
            s.changed = ticks;
            if (done.isEmpty()) return;
            s.mesh = new Mesh(s.key, capture.upload());
            for (BlockEntity be : done) ((Holder) be).vantix$mesh(s.mesh);
        }
        // a player's skin arrives later than their head
        s.again = heads ? ticks + 100 : 0;
    }

    /** Null when it isn't still, otherwise whether it's a player's head. */
    @SuppressWarnings("unchecked")
    private static @Nullable Boolean add(BlockEntity be, BlockPos origin, StillGpu.Capture capture) {
        var dispatcher = Minecraft.getInstance().getBlockEntityRenderDispatcher();
        var renderer = (BlockEntityRenderer<BlockEntity, BlockEntityRenderState>) (Object) dispatcher.getRenderer(be);
        if (renderer == null || renderer.shouldRenderOffScreen() || !be.getType().isValid(be.getBlockState())) return null;
        BlockEntityRenderState state = renderer.createRenderState();
        renderer.extractRenderState(be, state, 1f, Vec3.atCenterOf(be.getBlockPos()), null);
        if (!still(state)) return null;
        BlockPos p = be.getBlockPos();
        capture.submit(renderer, state, p.getX() - origin.getX(), p.getY() - origin.getY(), p.getZ() - origin.getZ());
        return state instanceof SkullBlockRenderState s && s.skullType == SkullBlock.Types.PLAYER;
    }
}
