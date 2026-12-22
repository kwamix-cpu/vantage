package vantage.perf;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import vantage.config.Prefs;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Skips drawing mobs, objects, chests, signs, heads and banners that are behind solid walls (1.3.14). The game draws
 * them all, unseen. The first frame after each tick notes what it was asked to draw, and a thread of its own works out
 * which of those you can't see, so the frame never waits for it. Anything not checked yet is drawn.
 *
 * Never skipped: players, projectiles, anything glowing, with a name or a rider, or that can draw outside its own box.
 */
public final class Walls {
    private Walls() {}

    /** The EntityCulling mod does the same job. */
    private static final boolean OTHER_MOD = FabricLoader.getInstance().isModLoaded("entityculling");

    /** Closer than this is always drawn. */
    private static final double NEAR = 4;
    /** Room around each box, for what sticks out of it and for how far things move between two checks. */
    private static final double ROOM = 0.35;

    /** What can't be seen, from the last check. Replaced whole, never changed. */
    private record Hidden(ClientLevel level, IntOpenHashSet entities, LongOpenHashSet blocks) {}

    private static volatile Hidden hidden;

    // what this tick's first frame was asked to draw: an entity id or a block position, and its box
    private static final List<Entity> askedEntities = new ArrayList<>();
    private static final List<BlockPos> askedBlocks = new ArrayList<>();
    private static boolean noting;
    private static Vec3 lastCam;

    private static final AtomicBoolean busy = new AtomicBoolean();
    private static Thread thread;
    private static volatile Job job;

    private record Job(ClientLevel level, Vec3 cam, Vec3 next, int[] ids, long[] blocks, double[] boxes) {}

    private static boolean on() { return Prefs.Performance.WALL_CULL.on() && !OTHER_MOD; }

    /** Another mod is already doing this, so the switch would do nothing. */
    public static boolean handledElsewhere() { return OTHER_MOD; }

    /** How many things aren't drawn right now because they're behind walls, for the Performance page. */
    public static int count() {
        Hidden h = hidden;
        return h == null || !on() ? 0 : h.entities.size() + h.blocks.size();
    }

    static void tick(Minecraft mc) {
        noting = on() && mc.level != null && mc.player != null && !mc.player.isSpectator();
        askedEntities.clear();
        askedBlocks.clear();
        if (!noting) hidden = null;
    }

    static boolean hides(Entity e) {
        if (noting) {
            if (canHide(e)) askedEntities.add(e);
        }
        Hidden h = hidden;
        // asked again here: a mob can start to glow or be ridden after it was checked
        return h != null && h.level == e.level() && h.entities.contains(e.getId()) && canHide(e);
    }

    static boolean hides(BlockEntity be) {
        if (!(be instanceof ChestBlockEntity || be instanceof EnderChestBlockEntity || be instanceof SignBlockEntity || be instanceof SkullBlockEntity
                || be instanceof BannerBlockEntity || be instanceof ShulkerBoxBlockEntity)) return false;
        if (noting) askedBlocks.add(be.getBlockPos());
        Hidden h = hidden;
        return h != null && h.level == be.getLevel() && h.blocks.contains(be.getBlockPos().asLong());
    }

    private static boolean canHide(Entity e) {
        if (e instanceof Player || e instanceof Projectile || e instanceof Display || e instanceof Guardian) return false;
        if (e.isVehicle() || e.isPassenger() || e.hasCustomName() || Minecraft.getInstance().shouldEntityAppearGlowing(e)) return false;
        // servers build big models on invisible mobs and armour stands, far outside their box
        return !(e.isInvisible() && (e instanceof ArmorStand || e instanceof LivingEntity));
    }

    /** After the world is drawn: hands what the frame asked for to the thread, once a tick. */
    public static void frameDone() {
        if (!noting) return;
        noting = false;
        ClientLevel level = Minecraft.getInstance().level;
        Vec3 cam = vantage.compat.Mc.cameraPos();
        if (level == null || cam == null) return;
        Vec3 before = lastCam;
        lastCam = cam;
        if (!busy.compareAndSet(false, true)) return; // still on the last one: keep its answer a tick longer
        try {
            int n = askedEntities.size(), m = askedBlocks.size();
            int[] ids = new int[n];
            long[] blocks = new long[m];
            double[] boxes = new double[(n + m) * 6];
            for (int i = 0; i < n; i++) {
                Entity e = askedEntities.get(i);
                AABB b = e.getBoundingBox();
                ids[i] = e.getId();
                // where it's going counts too, so it's drawn before it comes round a corner
                put(boxes, i, b.minX - ROOM + Math.min(0, e.getX() - e.xo), b.minY - ROOM + Math.min(0, e.getY() - e.yo), b.minZ - ROOM + Math.min(0, e.getZ() - e.zo),
                        b.maxX + ROOM + Math.max(0, e.getX() - e.xo), b.maxY + ROOM + Math.max(0, e.getY() - e.yo), b.maxZ + ROOM + Math.max(0, e.getZ() - e.zo));
            }
            for (int i = 0; i < m; i++) {
                BlockPos p = askedBlocks.get(i);
                blocks[i] = p.asLong();
                put(boxes, n + i, p.getX() - 0.1, p.getY() - 0.1, p.getZ() - 0.1, p.getX() + 1.1, p.getY() + 1.9, p.getZ() + 1.1);
            }
            // where you'll be a tick from now; a jump further than you can move is a teleport
            Vec3 move = before == null ? Vec3.ZERO : cam.subtract(before);
            Vec3 next = move.lengthSqr() < 1.0e-4 || move.lengthSqr() > 16 ? cam : cam.add(move.scale(1.5));
            job = new Job(level, cam, next, ids, blocks, boxes);
            start();
        } catch (Throwable t) {
            hidden = null;
            busy.set(false);
        }
        askedEntities.clear();
        askedBlocks.clear();
    }

    private static void put(double[] a, int i, double x0, double y0, double z0, double x1, double y1, double z1) {
        i *= 6;
        a[i] = x0; a[i + 1] = y0; a[i + 2] = z0; a[i + 3] = x1; a[i + 4] = y1; a[i + 5] = z1;
    }

    private static void start() {
        if (thread == null || !thread.isAlive()) {
            thread = new Thread(Walls::loop, "Vantage walls");
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            thread.start();
        }
        java.util.concurrent.locks.LockSupport.unpark(thread);
    }

    private static void loop() {
        while (true) {
            Job j = job;
            if (j == null) {
                java.util.concurrent.locks.LockSupport.park();
                continue;
            }
            job = null;
            try {
                hidden = check(j);
            } catch (Throwable t) {
                hidden = null; // the world changed under it: draw everything until the next check
            } finally {
                busy.set(false);
            }
        }
    }

    private static Hidden check(Job j) {
        World w = new World(j.level);
        IntOpenHashSet entities = new IntOpenHashSet();
        LongOpenHashSet blocks = new LongOpenHashSet();
        // a camera inside a block (sand on your head, third person in a wall) sees through it: hide nothing
        if (w.solid(floor(j.cam.x), floor(j.cam.y), floor(j.cam.z))) return new Hidden(j.level, entities, blocks);
        for (int i = 0; i < j.ids.length; i++) if (behind(w, j, i)) entities.add(j.ids[i]);
        for (int i = 0; i < j.blocks.length; i++) if (behind(w, j, j.ids.length + i)) blocks.add(j.blocks[i]);
        return new Hidden(j.level, entities, blocks);
    }

    private static boolean behind(World w, Job j, int i) {
        double[] a = j.boxes;
        i *= 6;
        double dx = (a[i] + a[i + 3]) / 2 - j.cam.x, dy = (a[i + 1] + a[i + 4]) / 2 - j.cam.y, dz = (a[i + 2] + a[i + 5]) / 2 - j.cam.z;
        if (dx * dx + dy * dy + dz * dz < NEAR * NEAR || a[i + 3] - a[i] < 0.01) return false;
        if (Sight.seen(w, j.cam.x, j.cam.y, j.cam.z, a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5])) return false;
        return j.next == j.cam || !Sight.seen(w, j.next.x, j.next.y, j.next.z, a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5]);
    }

    private static int floor(double v) { return (int) Math.floor(v); }

    /** The loaded world, remembering the last chunk because lines mostly stay in one. A chunk that isn't loaded hides nothing. */
    private static final class World implements Sight.Blocks {
        final ClientLevel level;
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        LevelChunk chunk;
        int cx = Integer.MIN_VALUE, cz;

        World(ClientLevel level) { this.level = level; }

        @Override public boolean solid(int x, int y, int z) {
            if (x >> 4 != cx || z >> 4 != cz) {
                cx = x >> 4;
                cz = z >> 4;
                chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
            }
            return chunk != null && chunk.getBlockState(pos.set(x, y, z)).isSolidRender();
        }
    }
}
