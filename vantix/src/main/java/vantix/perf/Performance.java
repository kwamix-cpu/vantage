package vantix.perf;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import vantix.compat.Mc;
import vantix.config.Looks;
import vantix.config.Prefs;
import vantix.look.Fogs;
import vantix.look.Shown;

/**
 * FPS boosts (1.3.5-beta.19): a lower frame rate while the game is minimized, in the background or idle, and not drawing mobs,
 * objects, particles and nametags that are far away. Players, what rides them (server nametags) and
 * projectiles (pearls, arrows) are always drawn, so nothing you need in a fight disappears.
 */
public final class Performance {
    private Performance() {}

    /**
     * The frame-rate cap for how the game is being used right now, or the game's own one (1.3.6-beta.18: the states
     * follow the idea of Dynamic FPS, MIT; none of its code is used): minimized, in the background, or idle.
     */
    public static int framerateLimit(int vanilla) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return vanilla;
        int cap = vanilla;
        try {
            if (Prefs.Performance.MINIMIZED_PAUSE.on() && vantix.compat.Mc.windowMinimized()) cap = Math.min(cap, 1);
        } catch (Throwable ignored) {
        }
        if (Prefs.Performance.BACKGROUND_FPS.on() && !mc.isWindowActive()) cap = Math.min(cap, Prefs.Performance.BACKGROUND_LIMIT.i());
        if (inMenu(mc)) cap = Math.min(cap, Prefs.Performance.MENU_LIMIT.i());
        if (idle()) cap = Math.min(cap, Prefs.Performance.IDLE_LIMIT.i());
        return Math.max(1, cap);
    }

    /** A menu is open over the game and nothing needs the frames: not a fight, a replay or the chat. */
    private static boolean inMenu(Minecraft mc) {
        if (!Prefs.Performance.MENU_FPS.on() || Link.fighting()) return false;
        var s = vantix.compat.Mc.screen();
        return s != null && !(s instanceof net.minecraft.client.gui.screens.ChatScreen) && !Link.watching();
    }

    /** A distance squared: the one you picked, or half of it with Fight boost while you fight. */
    private static double sq(int blocks) {
        double d = fighting() ? blocks / 2.0 : blocks;
        return d * d;
    }

    /** Fight boost is on and you're in a fight. */
    private static boolean fighting() {
        return Prefs.Performance.FIGHT_BOOST.on() && Link.fighting();
    }

    // ------------------------------------------------------------------ auto boost (1.3.14)
    // while your FPS is under the target, far things stop drawing a step at a time, and come back when it recovers

    /** How far things still draw at each step; the first is off. */
    private static final int[] AUTO_BLOCKS = {0, 48, 32, 20};
    private static int autoStep, autoTicks, lowFor, highFor;
    /** Seconds of good FPS before drawing further again. Doubles each time that turned out too early, so it never flickers. */
    private static int patience = 10, sinceBack = 999;

    private static void tickAuto(Minecraft mc) {
        if (!Prefs.Performance.AUTO_BOOST.on() || mc.level == null) { autoStep = lowFor = highFor = 0; patience = 10; return; }
        // a second at a time, and only while the game runs at its own speed
        if (++autoTicks < 20) return;
        autoTicks = 0;
        if (vantix.compat.Mc.screen() != null || !mc.isWindowActive() || idle()) { lowFor = highFor = 0; return; }
        // a limit you set below the target isn't low FPS, and VSync hovers just under its number
        double target = Math.min(Prefs.Performance.AUTO_TARGET.i(), mc.options.framerateLimit().get()) * 0.92;
        boolean low = vantix.compat.Mc.fps() < target;
        lowFor = low ? lowFor + 1 : 0;
        highFor = low ? 0 : highFor + 1;
        sinceBack++;
        if (lowFor >= 2 && autoStep < AUTO_BLOCKS.length - 1) {
            if (sinceBack < 10) patience = Math.min(160, patience * 2);
            autoStep++;
            lowFor = 0;
        } else if (highFor >= patience && autoStep > 0) {
            autoStep--;
            highFor = sinceBack = 0;
        }
    }

    /**
     * The distance squared for a kind of thing: yours when its switch is on, auto boost's when that's shorter. In a
     * fight, Fight boost halves the distance whether or not the switch is on, so it works by itself (1.3.14-beta.7).
     */
    private static double limit(boolean on, int blocks) {
        double own = on || fighting() ? sq(blocks) : Double.MAX_VALUE;
        return autoStep == 0 ? own : Math.min(own, sq(AUTO_BLOCKS[autoStep]));
    }

    // ------------------------------------------------------------------ idle and tab-out

    private static long lastInput = System.currentTimeMillis();
    private static double lastMouseX = Double.NaN, lastMouseY = Double.NaN;
    private static float lastYaw, lastPitch;
    private static boolean wasActive = true;
    private static long lastClean;

    /** Idle: the idle cap is on, no input for the minutes picked, the window in front, and no fight going on. */
    public static boolean idle() {
        if (!Prefs.Performance.IDLE_FPS.on() || Link.fighting()) return false;
        // watching a replay or session isn't idle, even with your hands off
        if (Link.watching()) return false;
        return System.currentTimeMillis() - lastInput >= Prefs.Performance.IDLE_MINUTES.i() * 60_000L;
    }

    /** Once a client tick: notices input (mouse, keys, turning) for the idle cap, and tidies memory on tab-out. */
    public static void tick(Minecraft mc) {
        ticks++;
        tickChunkSettings();
        vantix.still.Still.tick();
        vantix.item.Flat.tick();
        madeThisTick = 0;
        Link.tick(mc);
        Walls.tick(mc);
        tickAuto(mc);
        long now = System.currentTimeMillis();
        boolean input = false;
        try {
            double mx = mc.mouseHandler.xpos(), my = mc.mouseHandler.ypos();
            if (mx != lastMouseX || my != lastMouseY) input = true;
            lastMouseX = mx;
            lastMouseY = my;
        } catch (Throwable ignored) {
        }
        if (mc.player != null) {
            float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
            if (yaw != lastYaw || pitch != lastPitch) input = true;
            lastYaw = yaw;
            lastPitch = pitch;
        }
        var o = mc.options;
        if (o != null && (o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown()
                || o.keyJump.isDown() || o.keyAttack.isDown() || o.keyUse.isDown())) input = true;
        boolean active = mc.isWindowActive();
        if (active && !wasActive) input = true;   // coming back to the game counts as input
        if (input) lastInput = now;
        // leaving the window: a good moment for the clean-up the game would otherwise do later, maybe mid-fight
        if (!active && wasActive && Prefs.Performance.CLEAN_ON_TABOUT.on() && now - lastClean > 60_000) {
            lastClean = now;
            Thread t = new Thread(System::gc, "Vantix memory tidy");
            t.setDaemon(true);
            t.start();
        }
        wasActive = active;
    }

    /** What the frame rate is held to right now and why, for the Performance page. */
    public static String state() {
        Minecraft mc = Minecraft.getInstance();
        if (idle()) return "Idle: " + Prefs.Performance.IDLE_LIMIT.i() + " FPS until you move";
        if (mc != null && !mc.isWindowActive() && Prefs.Performance.BACKGROUND_FPS.on()) return "Background: " + Prefs.Performance.BACKGROUND_LIMIT.i() + " FPS";
        if (mc != null && inMenu(mc)) return "In a menu: " + Prefs.Performance.MENU_LIMIT.i() + " FPS";
        if (autoStep > 0) return "Low FPS: drawing " + AUTO_BLOCKS[autoStep] + " blocks far";
        if (fighting()) return "Fighting: shorter distances";
        return "Playing: your normal frame rate";
    }

    /** False to skip drawing this entity: a mob or object past the distance you picked, or behind a wall. */
    public static boolean shouldRender(Entity e, double camX, double camY, double camZ) {
        if (e == null || e instanceof Player || e instanceof Projectile) return true;
        if (!Shown.entity(e)) return false;
        return !tooFar(e, camX, camY, camZ) && !farText(e, camX, camY, camZ) && !Walls.hides(e);
    }

    /** Floating text past the nametag distance: text displays, and the unseen armour stands servers hang names on. */
    private static boolean farText(Entity e, double camX, double camY, double camZ) {
        if (!Prefs.Performance.NAMETAG_CULL.on()) return false;
        boolean text = e instanceof net.minecraft.world.entity.Display.TextDisplay
                || e instanceof net.minecraft.world.entity.decoration.ArmorStand a && a.isInvisible() && a.hasCustomName() && bare(a);
        return text && !nametagInRange(e, e.distanceToSqr(camX, camY, camZ));
    }

    /** Nothing worn or held, so an invisible stand is only its name. */
    private static boolean bare(net.minecraft.world.entity.decoration.ArmorStand a) {
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) if (!a.getItemBySlot(slot).isEmpty()) return false;
        return true;
    }

    /** What you need to see in a fight at any distance: crystals and lit TNT. */
    private static boolean danger(Entity e) {
        return e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal || e instanceof net.minecraft.world.entity.item.PrimedTnt
                || e instanceof net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
    }

    private static boolean tooFar(Entity e, double camX, double camY, double camZ) {
        boolean all = Prefs.Performance.ENTITY_CULL.on(), items = Prefs.Performance.ITEM_CULL.on();
        boolean fight = fighting();
        if (!all && !items && autoStep == 0 && !fight) return false;
        // the switch being on is a choice to hide crystals too; Fight boost by itself never does that
        if (fight && !all && autoStep == 0 && danger(e)) return false;
        double limit = limit(all, Prefs.Performance.ENTITY_DISTANCE.i());
        if ((items || fight) && (e instanceof net.minecraft.world.entity.item.ItemEntity || e instanceof net.minecraft.world.entity.ExperienceOrb))
            limit = Math.min(limit, sq(Prefs.Performance.ITEM_DISTANCE.i()));
        if (e.distanceToSqr(camX, camY, camZ) <= limit) return false;
        // servers use armour stands and text displays for floating text
        if (Prefs.Performance.KEEP_STANDS.on() && (e instanceof net.minecraft.world.entity.decoration.ArmorStand || e instanceof net.minecraft.world.entity.Display.TextDisplay)) return false;
        if (e == Minecraft.getInstance().getCameraEntity()) return false;
        // a server's nametag riding a player, or anything you ride
        return !(e.getRootVehicle() instanceof Player);
    }

    /** New particles since the last tick, for the limit. */
    private static int madeThisTick;
    private static int ticks;

    /** Whether this is the thread that draws. */
    public static boolean onMain() { return com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread(); }

    public static final boolean SCALABLELUX = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("scalablelux");

    /** Goes up by one each client tick. */
    public static int ticks() { return ticks; }

    /** Whether particles behind walls are left out. */
    public static boolean hidesParticles() { return Prefs.Performance.WALL_CULL.on(); }

    /** False to drop a particle spawned past the distance you picked. */
    public static boolean keepParticle(double x, double y, double z) {
        Minecraft mc = Minecraft.getInstance();
        int most = Prefs.Performance.PARTICLE_LIMIT.i();
        if (most > 0 && ++madeThisTick > most) return false;
        if (!Prefs.Performance.PARTICLE_CULL.on() && autoStep == 0 && !fighting()) return true;
        Entity cam = mc.getCameraEntity();
        if (cam == null) return true;
        double dx = x - cam.getX(), dy = y - cam.getEyeY(), dz = z - cam.getZ();
        return dx * dx + dy * dy + dz * dz <= limit(Prefs.Performance.PARTICLE_CULL.on(), Prefs.Performance.PARTICLE_DISTANCE.i());
    }

    /** False to hide a nametag past the distance you picked; distanceSq is what the game passes. */
    public static boolean nametagInRange(Entity e, double distanceSq) {
        if (e instanceof Player && !Looks.Things.PLAYER_NAMES.on()) return false;
        if (!Prefs.Performance.NAMETAG_CULL.on()) return true;
        double d = Prefs.Performance.NAMETAG_DISTANCE.i();
        if (!(e instanceof Player)) return distanceSq <= sq((int) d);
        return distanceSq <= d * d;
    }

    /**
     * False to skip drawing a block entity (chest, sign, head, banner, bed...) past the distance you picked
     * (1.3.6-beta.20, after the block entity culling in Titanium, LGPL; ideas only). Beacons always show:
     * their beam is meant to be seen from far away.
     */
    public static boolean blockEntityInRange(net.minecraft.world.level.block.entity.BlockEntity be) {
        if (be == null) return true;
        if (!Shown.blockEntity(be) || Walls.hides(be)) return false;
        if (!Prefs.Performance.BLOCK_ENTITY_CULL.on() && autoStep == 0 && !fighting()) return true;
        if (be instanceof net.minecraft.world.level.block.entity.BeaconBlockEntity) return true;
        Minecraft mc = Minecraft.getInstance();
        Entity cam = mc.getCameraEntity();
        if (cam == null) return true;
        var pos = be.getBlockPos();
        double dx = pos.getX() + 0.5 - cam.getX(), dy = pos.getY() + 0.5 - cam.getEyeY(), dz = pos.getZ() + 0.5 - cam.getZ();
        return dx * dx + dy * dy + dz * dz <= limit(Prefs.Performance.BLOCK_ENTITY_CULL.on(), Prefs.Performance.BLOCK_ENTITY_DISTANCE.i());
    }

    /** The same for a whole section of still blocks, by its middle; the game itself stops at 64 blocks. */
    public static boolean sectionInRange(double x, double y, double z) {
        Entity cam = Minecraft.getInstance().getCameraEntity();
        if (cam == null) return true;
        double most = Math.sqrt(Math.min(limit(Prefs.Performance.BLOCK_ENTITY_CULL.on(), Prefs.Performance.BLOCK_ENTITY_DISTANCE.i()), 64 * 64)) + 8;
        double dx = x - cam.getX(), dy = y - cam.getEyeY(), dz = z - cam.getZ();
        return dx * dx + dy * dy + dz * dz <= most * most;
    }

    // ------------------------------------------------------------------ culling (1.3.6-beta.22)
    // After the ideas in MoreCulling; written for this, none of its code is used.

    /** The settings the chunks were last built with; a change rebuilds them once. */
    private static int builtWith = -1;
    private static int changedTo, waited;

    /** Read on chunk-building threads: 0 off, 1 tops and bottoms, 2 every face against leaves. */
    public static volatile int leafMode = 1;

    /** Called once a tick: notices a change to the leaves or light settings and redraws the world for it, once you let go of the slider. */
    static void tickChunkSettings() {
        int m = Prefs.Performance.LEAF_CULL.i();
        leafMode = m;
        int now = ((vantix.world.BlockLight.settings() * 3 + m) * 2 + (Looks.Sky.BIOME_COLORS.on() ? 1 : 0)) * 8
                + (Prefs.World.CONNECTED.on() ? 2 : 0) + (Prefs.World.GLOWING.on() ? 1 : 0) + (Prefs.World.PANES.on() ? 4 : 0);
        tickLooks();
        if (builtWith == -1) builtWith = now;
        if (now != changedTo) { changedTo = now; waited = 0; }
        if (now == builtWith || ++waited < 5) return;
        builtWith = now;
        try { vantix.compat.Mc.reloadChunks(); } catch (Throwable ignored) {}
    }

    private static Boolean flatFog, smoothFog, ownTiles, adaptive;

    /** Settings that something has to be made again for. */
    private static void tickLooks() {
        Minecraft mc = Minecraft.getInstance();
        boolean flat = Fogs.flat(), smooth = Fogs.smooth(), own = Prefs.World.OWN_TILES.on(), late = Looks.Screen.ADAPTIVE.on();
        // only once the menu is closed: it takes a moment, and you may be stepping past it
        if (flatFog == null) {
            flatFog = flat;
            smoothFog = smooth;
            ownTiles = own;
        } else if ((flat != flatFog || smooth != smoothFog || own != ownTiles) && Mc.screen() == null) {
            flatFog = flat;
            smoothFog = smooth;
            ownTiles = own;
            mc.reloadResourcePacks();
        }
        if (adaptive == null) adaptive = late;
        else if (late != adaptive) {
            adaptive = late;
            var vsync = mc.options.enableVsync();
            if (vsync.get()) {
                vsync.set(false);
                vsync.set(true);
            }
        }
    }

    /** True to skip drawing a leaf face pressed against another leaf block. */
    public static boolean skipLeafFace(net.minecraft.world.level.block.state.BlockState neighbour, net.minecraft.core.Direction side) {
        int m = leafMode;
        if (m == 0 || !(neighbour.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)) return false;
        return m == 2 || side.getAxis() == net.minecraft.core.Direction.Axis.Y;
    }

    /** Drops the sign text you can't read: the side facing away, or all of it when the sign is far. */
    public static void trimSign(net.minecraft.world.level.block.entity.BlockEntity be,
                                net.minecraft.client.renderer.blockentity.state.SignRenderState s) {
        if (!Prefs.Performance.SIGN_TEXT_CULL.on() || be == null || s == null) return;
        net.minecraft.world.phys.Vec3 cam;
        try { cam = vantix.compat.Mc.cameraPos(); } catch (Throwable t) { return; }
        if (cam == null) return;
        var pos = be.getBlockPos();
        var state = be.getBlockState();
        double cx = pos.getX() + 0.5, cz = pos.getZ() + 0.5;
        if (state.getBlock() instanceof net.minecraft.world.level.block.SignBlock sign) {
            var c = sign.getSignHitboxCenterPosition(state);
            cx = pos.getX() + c.x;
            cz = pos.getZ() + c.z;
        }
        double dx = cx - cam.x, dy = pos.getY() + 0.5 - cam.y, dz = cz - cam.z;
        if (dx * dx + dy * dy + dz * dz > sq(Prefs.Performance.SIGN_TEXT_DISTANCE.i())) { s.frontText = null; s.backText = null; return; }
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.SignBlock sign)) return;
        // the same test the game uses to pick the side you edit, with a margin so text never pops when seen edge-on
        float facing = sign.getYRotationDegrees(state);
        float toCam = (float) (Math.toDegrees(Math.atan2(-dz, -dx)) - 90.0);
        float diff = Math.abs(net.minecraft.util.Mth.wrapDegrees(facing - toCam));
        if (diff < 75) s.backText = null;
        else if (diff > 105) s.frontText = null;
    }

    /** Drops the item or map in a frame seen from behind or past the distance picked. The frame stays. */
    public static void trimFrame(net.minecraft.world.entity.decoration.ItemFrame frame,
                                 net.minecraft.client.renderer.entity.state.ItemFrameRenderState s) {
        if (!Prefs.Performance.FRAME_CULL.on() || frame == null || s == null) return;
        if (s.item.isEmpty() && s.mapId == null) return;
        net.minecraft.world.phys.Vec3 cam;
        try { cam = vantix.compat.Mc.cameraPos(); } catch (Throwable t) { return; }
        if (cam == null) return;
        double dx = cam.x - frame.getX(), dy = cam.y - frame.getY(), dz = cam.z - frame.getZ();
        var dir = s.direction;
        boolean far = dx * dx + dy * dy + dz * dz > sq(Prefs.Performance.FRAME_DISTANCE.i());
        // behind: the camera is on the wall side of the frame's face
        boolean behind = dir != null && dx * dir.getStepX() + dy * dir.getStepY() + dz * dir.getStepZ() < -0.1;
        if (far || behind) {
            s.item.clear();
            s.mapId = null;
        }
    }

    // ------------------------------------------------------------------ presets (1.3.14)

    public static final String[] PRESETS = {"Quality", "Balanced", "Most FPS"};

    /**
     * What each preset sets: the option, then its value in Quality, Balanced and Most FPS. Quality keeps every default
     * that saves work you can't see (hidden leaf faces, unreadable signs, boost when FPS drops), so it's never slower
     * than untouched settings.
     */
    private static final Object[][] PRESET = {
            {Prefs.Performance.WALL_CULL, true, true, true}, {Prefs.Performance.AUTO_BOOST, true, true, true},
            {Prefs.Performance.ENTITY_CULL, false, true, true}, {Prefs.Performance.ENTITY_DISTANCE, 128, 64, 32},
            {Prefs.Performance.ITEM_CULL, false, true, true}, {Prefs.Performance.ITEM_DISTANCE, 64, 32, 16},
            {Prefs.Performance.PARTICLE_CULL, false, true, true}, {Prefs.Performance.PARTICLE_DISTANCE, 64, 32, 16},
            {Prefs.Performance.PARTICLE_LIMIT, 0, 0, 100},
            {Prefs.Performance.BLOCK_ENTITY_CULL, false, true, true}, {Prefs.Performance.BLOCK_ENTITY_DISTANCE, 96, 48, 24},
            {Prefs.Performance.NAMETAG_CULL, false, false, true}, {Prefs.Performance.NAMETAG_DISTANCE, 64, 48, 32},
            {Prefs.Performance.LEAF_CULL, 1, 1, 2}, {Prefs.Performance.SIGN_TEXT_CULL, true, true, true},
            {Prefs.Performance.SIGN_TEXT_DISTANCE, 24, 24, 12}, {Prefs.Performance.FRAME_CULL, true, true, true},
            {Prefs.Performance.FRAME_DISTANCE, 32, 32, 16},
            {Prefs.Performance.BACKGROUND_FPS, true, true, true}, {Prefs.Performance.MENU_FPS, false, false, true},
            {Prefs.Performance.FIGHT_BOOST, true, true, true}};

    @SuppressWarnings("unchecked")
    public static void preset(int i) {
        for (Object[] r : PRESET) {
            var o = (vantix.config.Option<Object>) r[0];
            if (!o.locked()) o.set(r[i + 1]);
        }
        vantix.config.Settings.save();
    }

    /** The preset your settings match, or -1 when you've changed something. */
    public static int presetNow() {
        for (int i = 0; i < PRESETS.length; i++) {
            boolean same = true;
            for (Object[] r : PRESET) same &= ((vantix.config.Option<?>) r[0]).get().equals(r[i + 1]);
            if (same) return i;
        }
        return -1;
    }

    /** Puts everything back to before Boost my FPS, or null when there's nothing to undo. Kept until you quit the game. */
    private static Runnable undo;

    public static boolean canUndo() { return undo != null; }

    /** One click: the Most FPS preset, and the game's own settings that cost the most frames turned down. */
    public static String boost() {
        var o = Minecraft.getInstance().options;
        java.util.List<Runnable> back = new java.util.ArrayList<>();
        for (Object[] r : PRESET) keep(back, (vantix.config.Option<?>) r[0]);
        preset(2);
        java.util.List<String> done = new java.util.ArrayList<>();
        turnDown(back, done, o.cloudStatus(), CloudStatus.OFF, "clouds off");
        turnDown(back, done, o.entityShadows(), false, "entity shadows off");
        turnDown(back, done, o.biomeBlendRadius(), 0, "biome blend off");
        if (o.particles().get() == ParticleStatus.ALL) turnDown(back, done, o.particles(), ParticleStatus.DECREASED, "fewer particles");
        if (o.entityDistanceScaling().get() > 0.75) turnDown(back, done, o.entityDistanceScaling(), 0.75, "entity distance 75%");
        if (o.renderDistance().get() > 8) turnDown(back, done, o.renderDistance(), 8, "render distance 8");
        o.save();
        undo = () -> back.forEach(Runnable::run);
        return done.isEmpty() ? "Boosted: Most FPS preset." : "Boosted: Most FPS preset, " + String.join(", ", done) + ".";
    }

    public static void undoBoost() {
        Runnable u = undo;
        undo = null;
        if (u == null) return;
        u.run();
        vantix.config.Settings.save();
        Minecraft.getInstance().options.save();
    }

    private static <T> void keep(java.util.List<Runnable> back, vantix.config.Option<T> o) {
        T was = o.own();
        back.add(() -> o.set(was));
    }

    private static <T> void turnDown(java.util.List<Runnable> back, java.util.List<String> done, net.minecraft.client.OptionInstance<T> o, T to, String text) {
        T was = o.get();
        if (was.equals(to)) return;
        try {
            o.set(to);
        } catch (Throwable t) {
            return;
        }
        back.add(() -> o.set(was));
        done.add(text);
    }
}
