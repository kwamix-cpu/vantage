package vantage.map;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.WaterFluid;
import vantage.compat.Mc;
import vantage.config.Extras;
import vantage.config.Settings;
import vantage.data.Io;
import vantage.tweaks.Waypoints;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The map of where you've been (2.0.0): one pixel a block, seen from above, for each world, server and dimension. How a block
 * becomes a colour (map colour times biome tint, water darker the deeper it is, hills lit from the north) is adapted
 * from another client, see THIRD_PARTY_NOTICES.md. It's kept in config/vantage/map as pictures of 256 x 256 blocks. It shows
 * land only: no mobs, no players and nothing under the ground.
 */
public final class WorldMap {
    private WorldMap() {}

    /** Blocks along the side of one picture. */
    public static final int SIZE = 256;
    private static final int MOST = 180;

    /** One picture of the map. Its pixels are 0 where nothing has been seen yet. */
    static final class Region {
        final String place, dimension;
        final int x, z;
        int[] argb;
        boolean asked, unsaved, stale = true;
        long used = System.currentTimeMillis();
        private Identifier id;
        private DynamicTexture texture;

        Region(String place, String dimension, int x, int z) {
            this.place = place;
            this.dimension = dimension;
            this.x = x;
            this.z = z;
        }

        int[] pixels() { return argb != null ? argb : (argb = new int[SIZE * SIZE]); }

        /** The picture on the graphics card, made again when it changed. Null while there's nothing in it. */
        Identifier texture() {
            used = System.currentTimeMillis();
            if (argb == null) return null;
            if (texture == null) {
                id = Mc.id("map/" + Integer.toHexString((place + dimension).hashCode()) + "_" + x + "_" + z);
                texture = new DynamicTexture(() -> "Vantage map", new NativeImage(SIZE, SIZE, false));
                Minecraft.getInstance().getTextureManager().register(id, texture);
                stale = true;
            }
            if (stale) {
                NativeImage img = texture.getPixels();
                for (int j = 0, i = 0; j < SIZE; j++) for (int k = 0; k < SIZE; k++) img.setPixel(k, j, argb[i++]);
                texture.upload();
                stale = false;
            }
            return id;
        }

        void close() {
            if (id != null) Minecraft.getInstance().getTextureManager().release(id);
            id = null;
            texture = null;
        }
    }

    private static final Map<String, Region> REGIONS = new HashMap<>();
    /** Pictures read from the disk, to be put in on the game's own thread. */
    private static final ConcurrentLinkedQueue<Runnable> READ = new ConcurrentLinkedQueue<>();
    /** When each chunk near you was last looked at, for the level you're in. */
    private static final it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap SEEN = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();
    private static ClientLevel level;
    private static String place, dimension;
    private static int at;
    private static long savedAt;
    /** Goes up when anything on the map changes. */
    private static int revision;

    public static int revision() { return revision; }

    private static boolean wanted() { return Extras.Maps.ENABLED.on() || vantage.hud.Hud.MINIMAP.enabled.on(); }

    // ------------------------------------------------------------------ looking around

    public static void tick(Minecraft mc) {
        for (Runnable r; (r = READ.poll()) != null; ) r.run();
        // in a replay the level holds an arena that isn't really there
        if (mc.level == null || mc.player == null || vantage.session.SessionPlayer.active() != null || vantage.replay.Replay3D.active != null) {
            if (mc.level == null && level != null) leave();
            return;
        }
        if (mc.level != level) {
            save();
            SEEN.clear();
            level = mc.level;
            place = Waypoints.where();
            dimension = Mc.dimension(level);
            at = 0;
        }
        if (place == null || !wanted()) return;
        long now = System.currentTimeMillis(), until = System.nanoTime() + 1_500_000L;
        int cx = mc.player.getBlockX() >> 4, cz = mc.player.getBlockZ() >> 4, far = Math.min(16, mc.options.getEffectiveRenderDistance());
        int all = (2 * far + 1) * (2 * far + 1);
        for (int looked = 0; looked < 160 && System.nanoTime() < until; looked++) {
            // round and round from the middle outward; the nine chunks around you come up every time
            int i = looked < 9 ? looked : (at = at + 1 >= all ? 9 : Math.max(9, at + 1));
            int[] o = spiral(i);
            int x = cx + o[0], z = cz + o[1], away = Math.max(Math.abs(o[0]), Math.abs(o[1]));
            long key = (long) x << 32 | z & 0xFFFFFFFFL, last = SEEN.get(key);
            if (now - last < (away <= 1 ? 1200 : away <= 4 ? 8000 : 60_000)) continue;
            if (!level.getChunkSource().hasChunk(x, z)) continue;
            // without its northern neighbour its first row couldn't be lit: wait for that one, unless it's at the edge
            if (last == 0 && away < far && !level.getChunkSource().hasChunk(x, z - 1)) continue;
            SEEN.put(key, now);
            look(level, x, z, mc.player.getBlockY());
        }
        if (now - savedAt > 30_000) save();
        if (REGIONS.size() > MOST) forget(now);
    }

    /** The i-th step of a square spiral around (0, 0). */
    static int[] spiral(int i) {
        if (i == 0) return new int[]{0, 0};
        int ring = (int) Math.ceil((Math.sqrt(i + 1) - 1) / 2), side = 2 * ring, step = i - (2 * ring - 1) * (2 * ring - 1);
        return switch (step / side) {
            case 0 -> new int[]{ring, -ring + 1 + step % side};
            case 1 -> new int[]{ring - 1 - step % side, ring};
            case 2 -> new int[]{-ring, ring - 1 - step % side};
            default -> new int[]{-ring + 1 + step % side, -ring};
        };
    }

    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos(), WATER = new BlockPos.MutableBlockPos();

    private static void look(ClientLevel level, int cx, int cz, int eye) {
        LevelChunk chunk = level.getChunk(cx, cz), north = level.getChunkSource().hasChunk(cx, cz - 1) ? level.getChunk(cx, cz - 1) : null;
        boolean roof = level.dimensionType().hasCeiling();
        Region r = region(place, dimension, cx >> 4, cz >> 4);
        int[] px = r.pixels();
        int ox = (cx & 15) << 4, oz = (cz & 15) << 4;
        int[] before = new int[16];
        for (int x = 0; x < 16; x++) before[x] = north == null ? Integer.MIN_VALUE : top(north, x, 15, roof, eye);
        boolean changed = false;
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++) {
                int h = top(chunk, x, z, roof, eye), c = colour(level, chunk, x, z, h, before[x]);
                before[x] = h;
                int i = (oz + z) * SIZE + ox + x;
                if (c != 0 && px[i] != c) { px[i] = c; changed = true; }
            }
        if (!changed) return;
        r.unsaved = r.stale = true;
        revision++;
    }

    /** The height of the highest block of a column, or MIN_VALUE when it's empty. Under a roof, the floor nearest your height. */
    private static int top(LevelChunk chunk, int x, int z, boolean roof, int eye) {
        int least = chunk.getMinY();
        if (!roof) {
            int h = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            return h < least ? Integer.MIN_VALUE : h;
        }
        int bx = chunk.getPos().getMinBlockX() + x, bz = chunk.getPos().getMinBlockZ() + z, y = eye + 4;
        int stop = Math.max(least, eye - 80);
        while (y > stop && !chunk.getBlockState(POS.set(bx, y, bz)).isAir()) y--;   // inside rock: down to the next open space
        while (y > stop && chunk.getBlockState(POS.set(bx, y, bz)).isAir()) y--;
        return y <= stop ? Integer.MIN_VALUE : y;
    }

    private static int colour(ClientLevel level, LevelChunk chunk, int x, int z, int h, int north) {
        if (h == Integer.MIN_VALUE) return 0;
        try {
            POS.set(chunk.getPos().getMinBlockX() + x, h, chunk.getPos().getMinBlockZ() + z);
            BlockState state = chunk.getBlockState(POS);
            // glass, torches and tall grass have no map colour: what's under them does
            for (int i = 0; i < 24 && POS.getY() > chunk.getMinY() && (state.isAir() || state.getMapColor(level, POS) == MapColor.NONE); i++)
                state = chunk.getBlockState(POS.move(0, -1, 0));
            if (state.isAir()) return 0;
            int rgb, tint = -1;
            boolean water = state.getFluidState().getType() instanceof WaterFluid;
            try {
                tint = Mc.tint(state, level, POS);
            } catch (RuntimeException ignored) {
            }
            if (water) {
                WATER.set(POS);
                int depth = 0;
                while (depth < 12 && WATER.getY() > chunk.getMinY() && chunk.getBlockState(WATER.move(0, -1, 0)).getFluidState().getType() instanceof WaterFluid) depth++;
                rgb = light(tint == -1 ? 0x2660CC : tint, Math.max(0.42f, 1 - depth * 0.07f));
            } else {
                rgb = state.getFluidState().isEmpty() ? state.getMapColor(level, POS).col : 0xE2691E;   // lava
                if (tint != -1) rgb = tinted(rgb, tint);
            }
            return 0xFF000000 | light(rgb, hill(h, north));
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** How bright a column is: lit when it stands above its northern neighbour, in shade below it. */
    static float hill(int h, int north) { return north == Integer.MIN_VALUE ? 1 : Math.max(0.62f, Math.min(1.32f, 1 + (h - north) * 0.075f)); }

    /** Map colours of plants are green already: the biome's own colour, as bright as the map would have it. */
    static int tinted(int rgb, int tint) {
        int r = tint >> 16 & 255, g = tint >> 8 & 255, b = tint & 255, bright = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
        float k = (0.55f * 255 + 0.45f * bright) / 255f;
        return light(r << 16 | g << 8 | b, k);
    }

    static int light(int rgb, float k) {
        int r = Math.min(255, Math.round((rgb >> 16 & 255) * k)), g = Math.min(255, Math.round((rgb >> 8 & 255) * k)), b = Math.min(255, Math.round((rgb & 255) * k));
        return r << 16 | g << 8 | b;
    }

    // ------------------------------------------------------------------ the pictures

    /** The picture at these coordinates (in pictures); read from the disk when it's first asked for. Game thread. */
    static Region region(String place, String dimension, int x, int z) {
        String key = place + "|" + dimension + "|" + x + "|" + z;
        Region r = REGIONS.get(key);
        if (r == null) REGIONS.put(key, r = new Region(place, dimension, x, z));
        r.used = System.currentTimeMillis();
        if (!r.asked) {
            r.asked = true;
            Region to = r;
            Path f = file(r);
            Io.run(() -> {
                if (!Files.exists(f)) return;
                BufferedImage img;
                try (var in = Files.newInputStream(f)) {
                    img = ImageIO.read(in);
                } catch (Exception e) {
                    return;   // half written or not a picture: it's drawn again as you walk
                }
                if (img == null || img.getWidth() != SIZE || img.getHeight() != SIZE) return;
                int[] old = img.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
                READ.add(() -> {
                    int[] px = to.pixels();
                    for (int i = 0; i < px.length; i++) if (px[i] == 0 && old[i] >>> 24 == 255) px[i] = old[i];   // what you've seen since is newer
                    to.stale = true;
                    revision++;
                });
            });
        }
        return r;
    }

    /** The pixel of a block where you are now, 0 when it hasn't been seen. */
    static int pixel(Region[] near, int minX, int minZ, int wide, int x, int z) {
        int i = ((z >> 8) - minZ) * wide + (x >> 8) - minX;
        if (i < 0 || i >= near.length || near[i].argb == null) return 0;
        return near[i].argb[(z & 255) * SIZE + (x & 255)];
    }

    public static String place() { return place; }

    public static String dimension() { return dimension; }

    static Path folder() { return Settings.dir().resolve("map"); }

    private static Path file(Region r) {
        return folder().resolve(name(r.place)).resolve(name(r.dimension)).resolve(r.x + "_" + r.z + ".png");
    }

    /** A name any system can save, still telling two places apart whose names only differ in what it can't. */
    static String name(String s) {
        String t = s.replaceAll("[^A-Za-z0-9._-]", "_");
        if (t.length() > 60) t = t.substring(0, 60);
        return t.equals(s) ? t : t + "-" + Integer.toHexString(s.hashCode());
    }

    /** Writes what changed since the last time. */
    public static void save() {
        savedAt = System.currentTimeMillis();
        for (Region r : REGIONS.values()) save(r);
    }

    private static void save(Region r) {
        if (!r.unsaved || r.argb == null) return;
        r.unsaved = false;
        Path f = file(r);
        int[] copy = r.argb.clone();
        // the picture on the disk is read before this runs, on the same thread; what it had is put in here too
        Io.run(() -> {
            BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
            if (Files.exists(f)) {
                try (var in = Files.newInputStream(f)) {
                    BufferedImage old = ImageIO.read(in);
                    if (old != null && old.getWidth() == SIZE && old.getHeight() == SIZE) {
                        int[] was = old.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
                        for (int i = 0; i < copy.length; i++) if (copy[i] == 0) copy[i] = was[i];
                    }
                } catch (Exception ignored) {
                }
            }
            img.setRGB(0, 0, SIZE, SIZE, copy, 0, SIZE);
            try {
                Files.createDirectories(f.getParent());
                Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
                try (var out = Files.newOutputStream(tmp)) {
                    ImageIO.write(img, "png", out);
                }
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException e) {
                vantage.Vantage.LOG.warn("Couldn't save a piece of the map", e);
            }
        });
    }

    /** Lets go of the ones nobody has looked at for a while. */
    private static void forget(long now) {
        List<String> gone = new ArrayList<>();
        for (var e : REGIONS.entrySet()) if (now - e.getValue().used > 20_000) gone.add(e.getKey());
        for (String k : gone) {
            Region r = REGIONS.remove(k);
            save(r);
            r.close();
        }
    }

    private static void leave() {
        save();
        for (Region r : REGIONS.values()) r.close();
        REGIONS.clear();
        SEEN.clear();
        level = null;
        place = null;
    }
}
