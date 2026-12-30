package vantage.map;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.Extras;
import vantage.config.IntOption;
import vantage.hud.HudModule;
import vantage.remote.Community;
import vantage.tweaks.Waypoints;
import vantage.ui.Theme;

/**
 * The minimap (2.0.0): the land round you from {@link WorldMap}, north at the top, with your waypoints and your party on it.
 * The idea comes from Aurora Client. Other players and mobs are never on it, so it's a map and not a radar.
 */
public final class MinimapHud extends HudModule {
    final IntOption radius = own(new IntOption("hud.minimap.radius", "Shows", "How far the map reaches each way", 64, 24, 192, 8, v -> v + " blocks"));
    final ChoiceOption shape = own(new ChoiceOption("hud.minimap.shape", "Shape", "Round or square", 0, "Round", "Square"));
    final BoolOption coordinates = own(new BoolOption("hud.minimap.coords", "Coordinates", "Where you are, under the map", true));
    final BoolOption points = own(new BoolOption("hud.minimap.points", "Waypoints", "Your waypoints, waiting at the edge when they're farther away", true));
    final BoolOption party = own(new BoolOption("hud.minimap.party", "Party", "Party members near you", true));
    final BoolOption north = own(new BoolOption("hud.minimap.north", "Compass letters", "N, E, S and W round the edge", true));

    /** Units along a side, and how many pixels the picture has for each. */
    private static final int D = 80, FINE = 3, PX = D * FINE;

    public MinimapHud() {
        super("minimap", "Minimap", "The land around you, with your waypoints and party", true, 2, -6, 6, false, 0);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.LAND; }

    /** The map has an edge of its own. */
    @Override protected boolean sizedBackground() { return false; }

    /** A square map has corners, and so does the box round the coordinates. */
    @Override protected boolean cornered() { return shape.i() == 1 || coordinates.on(); }

    @Override public int width(Font f) { return D; }

    @Override public int height(Font f) { return D + (coordinates.on() && !hiddenCoords() ? 13 : 0); }

    @Override public boolean active() { return true; }

    private static boolean hiddenCoords() { return Extras.Stream.ENABLED.on() && Extras.Stream.COORDS.on(); }

    // ------------------------------------------------------------------ the picture

    private Identifier id;
    private DynamicTexture texture;
    private String drawnFor = "";

    @Override public void draw(Gfx g, Font f, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        boolean sample = mc.player == null || mc.level == null || WorldMap.place() == null;
        double px = sample ? 0 : mc.player.getX(), pz = sample ? 0 : mc.player.getZ();
        float yaw = sample ? 215 : mc.player.getYRot();
        boolean round = shape.i() == 0;
        double per = 2.0 * radius.i() / PX;   // blocks for one pixel
        int rim = highlight();
        String now = sample + "|" + (long) Math.floor(px / per) + "|" + (long) Math.floor(pz / per) + "|" + radius.i() + round + cornerRadius() + "," + rim + "|" + WorldMap.revision() + WorldMap.dimension();
        if (!now.equals(drawnFor)) {
            drawnFor = now;
            compose(sample, Math.floor(px / per) * per, Math.floor(pz / per) * per, per, round, rim);
        }
        if (id != null) g.blit(id, 0, 0, D, D, 0, 0, PX, PX, PX, PX, 0xFFFFFFFF);

        String dim = sample ? Waypoints.OVERWORLD : WorldMap.dimension();
        if (points.on()) {
            if (sample) {
                mark(g, 24, -30, 0xFFFFC53D, round);
                mark(g, -34, 6, 0xFF8F9BFF, round);
            } else for (Waypoints.Point p : Waypoints.list()) {
                double[] at = p.hidden && p != Waypoints.tracked ? null : Waypoints.spot(p, dim, Extras.Points.NETHER.on());
                if (at != null) mark(g, (at[0] - px) * D / 2 / radius.i(), (at[2] - pz) * D / 2 / radius.i(), 0xFF000000 | p.color, round);
            }
        }
        if (party.on() && !sample) for (Community.Member m : Community.party()) {
            var p = mc.level.getPlayerByUUID(m.id());
            if (p == null || p == mc.player) continue;
            double x = (p.getX() - px) * D / 2 / radius.i(), z = (p.getZ() - pz) * D / 2 / radius.i();
            if (!inside(x, z, round, D / 2.0 - 6)) continue;
            int cx = (int) Math.round(D / 2.0 + x), cy = (int) Math.round(D / 2.0 + z);
            Theme.box(g, cx - 4, cy - 4, 9, 9, Theme.accent());
            if (p instanceof net.minecraft.client.player.AbstractClientPlayer a) g.face(a.getSkin(), cx - 3, cy - 3, 7);
        }
        MapArrow.draw(g, D / 2f, D / 2f, 11, yaw);
        if (north.on()) {
            int e = 7;
            letter(g, f, "N", D / 2, e, 0xFFFFFFFF);
            letter(g, f, "E", D - e, D / 2, 0xB0FFFFFF);
            letter(g, f, "S", D / 2, D - e, 0xB0FFFFFF);
            letter(g, f, "W", e, D / 2, 0xB0FFFFFF);
        }
        if (coordinates.on() && !hiddenCoords()) {
            String t = sample ? "128, 64, -342" : (int) Math.floor(px) + ", " + (int) Math.floor(mc.player.getY()) + ", " + (int) Math.floor(pz);
            int tw = Theme.width(f, t);
            Theme.box(g, (D - tw) / 2 - 5, D + 1, tw + 10, 12, 0xA00A111C);
            text(g, f, t, (D - tw) / 2, D + 3, Theme.TEXT);
        }
    }

    private static void letter(Gfx g, Font f, String s, int cx, int cy, int color) {
        g.push();
        g.translate(cx, cy);
        g.scale(0.75f, 0.75f);
        g.text(f, s, -Theme.width(f, s) / 2, -4, color, true);
        g.pop();
    }

    static boolean inside(double x, double z, boolean round, double r) { return round ? x * x + z * z <= r * r : Math.abs(x) <= r && Math.abs(z) <= r; }

    /** Pulls a point outside the map in to its edge. */
    static double[] keep(double x, double z, boolean round, double r) {
        double far = round ? Math.sqrt(x * x + z * z) : Math.max(Math.abs(x), Math.abs(z));
        return far <= r ? new double[]{x, z} : new double[]{x / far * r, z / far * r};
    }

    private static void mark(Gfx g, double x, double z, int color, boolean round) {
        double[] at = keep(x, z, round, D / 2.0 - 5);
        diamond(g, (float) (D / 2.0 + at[0]), (float) (D / 2.0 + at[1]), 1, color);
    }

    /** A waypoint's diamond around (cx, cy). */
    static void diamond(Gfx g, float cx, float cy, float size, int color) {
        g.push();
        g.translate(cx - 0.5f, cy - 0.5f);
        g.scale(size, size);
        for (int r = 4, i = 0; i < 2; r--, i++)
            for (int y = -r; y <= r; y++) {
                int half = r - Math.abs(y);
                g.fill(-half, y, half + 1, y + 1, i == 0 ? 0xE00A111C : color);
            }
        g.pop();
    }

    private void compose(boolean sample, double cx, double cz, double per, boolean round, int rim) {
        if (texture == null) {
            texture = new DynamicTexture(() -> "Vantage minimap", new NativeImage(PX, PX, false));
            id = Mc.id("minimap");
            Minecraft.getInstance().getTextureManager().register(id, texture);
        }
        NativeImage img = texture.getPixels();
        double half = PX / 2.0;
        int x0 = (int) Math.floor(cx - half * per) >> 8, z0 = (int) Math.floor(cz - half * per) >> 8;
        int x1 = (int) Math.floor(cx + half * per) >> 8, z1 = (int) Math.floor(cz + half * per) >> 8, wide = x1 - x0 + 1;
        WorldMap.Region[] near = null;
        if (!sample) {
            near = new WorldMap.Region[wide * (z1 - z0 + 1)];
            for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) near[(z - z0) * wide + x - x0] = WorldMap.region(WorldMap.place(), WorldMap.dimension(), x, z);
        }
        double line = 1.3 * FINE, corner = (cornerRadius() < 0 ? 5 : cornerRadius()) * FINE;
        for (int j = 0; j < PX; j++) {
            double dy = j + 0.5 - half;
            for (int i = 0; i < PX; i++) {
                double dx = i + 0.5 - half, in;   // how far inside the edge this pixel is
                if (round) in = half - Math.sqrt(dx * dx + dy * dy);
                else {
                    double qx = Math.abs(dx) - half + corner, qy = Math.abs(dy) - half + corner;
                    in = -(Math.min(Math.max(qx, qy), 0) + Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) - corner);
                }
                if (in <= 0) { img.setPixel(i, j, 0); continue; }
                int bx = (int) Math.floor(cx + dx * per), bz = (int) Math.floor(cz + dy * per);
                int c = sample ? sample(bx, bz) : WorldMap.pixel(near, x0, z0, wide, bx, bz);
                if (c == 0) c = 0xFF101A28;
                if (in < line + 2 * FINE) c = Theme.mix(c, 0xFF0A111C, (float) (0.35 * Math.min(1, (line + 2 * FINE - in) / (2 * FINE))));   // a soft shade inside the rim
                if (in < line + 1) c = Theme.mix(c, rim | 0xFF000000, (float) Math.min(1, line + 1 - in) * (rim >>> 24) / 255f);
                img.setPixel(i, j, Theme.alpha(c, (int) Math.round(255 * Math.min(1, in))));
            }
        }
        texture.upload();
    }

    /** Made-up land for the menu while you're in no world. */
    static int sample(int x, int z) {
        double h = Math.sin(x * 0.045 + 1) + Math.sin(z * 0.06) + 0.6 * Math.sin((x + z) * 0.09) + 0.25 * Math.sin(x * 0.31) * Math.sin(z * 0.27);
        double n = Math.sin(x * 0.045 + 1) + Math.sin((z - 1) * 0.06) + 0.6 * Math.sin((x + z - 1) * 0.09) + 0.25 * Math.sin(x * 0.31) * Math.sin((z - 1) * 0.27);
        int rgb = h < -0.9 ? 0x2F6FD0 : h < -0.7 ? 0xE0D6A0 : h > 1.5 ? 0x8C8C8C : 0x6FA64A;
        return 0xFF000000 | WorldMap.light(rgb, (float) Math.max(0.75, Math.min(1.25, 1 + (h - n) * 2.2)));
    }
}
