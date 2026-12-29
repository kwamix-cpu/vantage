package vantage.tweaks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import vantage.combat.FightTracker;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.config.Settings;
import vantage.data.Io;
import vantage.ui.Theme;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static vantage.config.Extras.Points.*;

/**
 * Waypoints: places you saved, for each world and server, shown on your screen where they are. The idea comes from Waypoints
 * Plus; written for Vantage. They live in config/vantage/waypoints.json, apart from the settings, so a profile or pasted
 * settings never touch them. Only you see them, and only places you saved: nothing here looks at other players.
 */
public final class Waypoints {
    private Waypoints() {}

    /** One place. Read and written by Gson. */
    public static final class Point {
        public String name = "Waypoint";
        public int x, y, z;
        public String dimension = OVERWORLD;
        public int color = 0xFF22C3E6;
        public boolean hidden;
        /** The one kept at the last place you died. */
        public boolean death;

        /** What it's called, also when its name was left empty. */
        public String title() { return name.isBlank() ? "Waypoint" : name; }
    }

    public static final String OVERWORLD = "minecraft:overworld", NETHER_ID = "minecraft:the_nether", END = "minecraft:the_end";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** Every world's and server's places, by {@link #where()}. */
    private static Map<String, List<Point>> all;
    /** The world or server you're on now, worked out once per connection. */
    private static Object connection;
    private static String here;
    private static boolean wasDead;
    private static KeyMapping add, toggle;

    public static KeyMapping toggleKey() { return toggle; }

    /** Opens the world map (2.0.0). */
    public static KeyMapping map;
    /** The place you're being shown the way to: it stays on your screen until you get there (2.0.0). Not saved. */
    public static Point tracked;

    static void init() {
        add = vantage.Binds.add("Add a waypoint", "Saves the place you stand at and opens it, to name it", 66); // B
        toggle = vantage.Binds.add("Toggle waypoints", "Shows or hides every waypoint", -1);
        map = vantage.Binds.add("World map", "Everywhere you've been, with your waypoints on it", 77); // M
    }

    static void tick(Minecraft mc) {
        if (mc.getConnection() != connection) {
            connection = mc.getConnection();
            here = null;
            wasDead = false;
            tracked = null;
        }
        vantage.map.WorldMap.tick(mc);
        while (map.consumeClick()) if (Mc.screen() == null) vantage.map.WorldMapScreen.open();
        if (tracked != null) {
            Double far = away(tracked);
            if (far != null && far < 4 || !list().contains(tracked)) tracked = null;
        }
        while (toggle.consumeClick()) ENABLED.toggle();
        while (add.consumeClick()) {
            if (mc.player == null || Mc.screen() != null || !ENABLED.on()) continue;
            vantage.ui.pages.WaypointsPage.show(addHere());
        }
        boolean dead = mc.player != null && mc.player.isDeadOrDying();
        if (dead && !wasDead && ENABLED.on() && DEATH.on()) died(mc);
        wasDead = dead;
    }

    // ------------------------------------------------------------------ the places

    /** What the places here are saved under: the server's address, or the world's folder. Null when you're in neither. */
    public static String where() {
        if (here != null) return here;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        var world = mc.getSingleplayerServer();
        if (world != null) {
            Path folder = world.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            return here = "world " + folder.getFileName();
        }
        var server = mc.getCurrentServer();
        return here = server(server == null || server.ip == null ? "other" : server.ip);
    }

    /** One server, however its address was typed: capitals, a dot at the end and the usual port change nothing. */
    static String server(String address) {
        return "server " + address.strip().toLowerCase(java.util.Locale.ROOT).replaceFirst(":25565$", "").replaceFirst("\\.$", "");
    }

    private static Path file() { return Settings.dir().resolve("waypoints.json"); }

    /** The places in this world or on this server, newest first. Empty when you're in neither. */
    public static List<Point> list() {
        String w = where();
        if (w == null) return List.of();
        if (all == null) load();
        return all.computeIfAbsent(w, k -> new ArrayList<>());
    }

    private static void load() {
        all = new TreeMap<>();
        if (!Files.exists(file())) return;
        try {
            Map<String, List<Point>> read = GSON.fromJson(JsonParser.parseString(Files.readString(file())), new TypeToken<Map<String, List<Point>>>() {}.getType());
            if (read == null) return;
            read.forEach((k, v) -> {
                if (v == null) return;
                v.removeIf(p -> p == null || p.name == null || p.dimension == null);
                all.computeIfAbsent(k.startsWith("server ") ? server(k.substring(7)) : k, x -> new ArrayList<>()).addAll(v);
            });
        } catch (Exception e) {
            vantage.Vantage.LOG.warn("Couldn't read your waypoints", e);
            // keep the file that couldn't be read: the next save would replace it
            try {
                Files.copy(file(), file().resolveSibling("waypoints-unreadable.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
            }
        }
    }

    public static void save() {
        if (all == null) return;
        Map<String, List<Point>> out = new TreeMap<>(all);
        out.values().removeIf(List::isEmpty);
        String json = GSON.toJson(out);
        Io.run(() -> {
            try {
                Files.createDirectories(Settings.dir());
                Path tmp = Settings.dir().resolve("waypoints.json.tmp");
                Files.writeString(tmp, json);
                Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception e) {
                vantage.Vantage.LOG.warn("Couldn't save your waypoints", e);
            }
        });
    }

    /** Saves the place you stand at. Null when you're not in a world. */
    public static Point addHere() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        Point p = new Point();
        List<Point> l = list();
        int n = l.size() + 1;
        while (named(l, "Waypoint " + n)) n++;
        p.name = "Waypoint " + n;
        p.color = Theme.PALETTE[(n - 1) * 5 % Theme.PALETTE.length]; // far apart in the palette, so neighbours look different
        moveHere(p);
        return add(p);
    }

    private static boolean named(List<Point> l, String name) { return l.stream().anyMatch(p -> p.name.equals(name)); }

    /** Puts a place where you stand. */
    public static void moveHere(Point p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        var at = mc.player.blockPosition();
        p.x = at.getX();
        p.y = at.getY();
        p.z = at.getZ();
        p.dimension = Mc.dimension(mc.level);
    }

    public static Point add(Point p) {
        if (where() == null) return null;
        list().add(0, p);
        save();
        return p;
    }

    public static void remove(Point p) {
        if (where() != null && list().remove(p)) save();
    }

    private static void died(Minecraft mc) {
        list().removeIf(p -> p.death);
        Point p = new Point();
        p.name = "Last death";
        p.color = 0xFFEF4444;
        p.death = true;
        moveHere(p);
        add(p);
    }

    // ------------------------------------------------------------------ sharing

    /** "Base 120 64 -30 overworld": easy to read, type and paste. */
    public static String share(Point p) {
        return p.title() + " " + p.x + " " + p.y + " " + p.z + " " + p.dimension.substring(p.dimension.indexOf(':') + 1);
    }

    /** Three numbers with spaces, commas, or x: y: z: between them. With more than three, a name like "Base 2" keeps the first ones. */
    private static final Pattern SHARED = Pattern.compile("(?i)^(.*)(?<![\\d.\\-])(-?\\d{1,8})(?:\\.\\d+)?[\\s,;/]+(?:y\\s*[:=]?\\s*)?(-?\\d{1,5})(?:\\.\\d+)?[\\s,;/]+(?:z\\s*[:=]?\\s*)?(-?\\d{1,8})(?:\\.\\d+)?(?![\\d.])(.*)$");

    /** Reads a place out of a line of text (what {@link #share} makes, or coordinates from chat), or null. */
    public static Point read(String text, String dimension) {
        if (text == null) return null;
        Matcher m = SHARED.matcher(text.strip().lines().findFirst().orElse(""));
        if (!m.matches()) return null;
        Point p = new Point();
        String name = m.group(1).strip().replaceAll("(?i)(\\bx\\s*[:=]?)?[\\s:,(\\[\\-]*$", "").strip();
        p.name = name.isEmpty() ? "Pasted" : name.length() > 32 ? name.substring(0, 32) : name;
        p.x = Integer.parseInt(m.group(2));
        p.y = Integer.parseInt(m.group(3));
        p.z = Integer.parseInt(m.group(4));
        String rest = m.group(5).toLowerCase(java.util.Locale.ROOT);
        p.dimension = rest.contains("nether") ? NETHER_ID : rest.contains("the_end") || rest.matches(".*\\bend\\b.*") ? END : rest.contains("overworld") ? OVERWORLD : dimension;
        return p;
    }

    public static String dimensionName(String id) {
        return switch (id) {
            case OVERWORLD -> "Overworld";
            case NETHER_ID -> "Nether";
            case END -> "End";
            default -> id.substring(id.indexOf(':') + 1).replace('_', ' ');
        };
    }

    // ------------------------------------------------------------------ on your screen

    /** Where a place shows in this dimension, or null when it doesn't: {x, y, z}. */
    public static double[] spot(Point p, String dimension, boolean linked) {
        if (p.dimension.equals(dimension)) return new double[]{p.x + 0.5, p.y, p.z + 0.5};
        if (!linked) return null;
        // eight blocks in the Overworld are one in the Nether; heights aren't linked
        if (p.dimension.equals(OVERWORLD) && dimension.equals(NETHER_ID)) return new double[]{Math.floorDiv(p.x, 8) + 0.5, p.y, Math.floorDiv(p.z, 8) + 0.5};
        if (p.dimension.equals(NETHER_ID) && dimension.equals(OVERWORLD)) return new double[]{p.x * 8 + 0.5, p.y, p.z * 8 + 0.5};
        return null;
    }

    /** How far away a place is, or null when it's in another dimension or you're in no world. */
    public static Double away(Point p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        double[] at = spot(p, Mc.dimension(mc.level), false);
        return at == null ? null : Math.sqrt(mc.player.distanceToSqr(at[0], at[1], at[2]));
    }

    public static String far(double blocks) { return blocks < 999.5 ? Math.round(blocks) + "m" : String.format(java.util.Locale.ROOT, "%.1fkm", blocks / 1000); }

    /** A place on its way to the screen: where its marker goes, how far away it is, and others that fall on the same spot. */
    private static final class Mark {
        final Point p;
        final double distance;
        final float x, y, top;
        final boolean edge;
        int more;

        Mark(Point p, double distance, float x, float y, float top, boolean edge) {
            this.p = p;
            this.distance = distance;
            this.x = x;
            this.y = y;
            this.top = top;
            this.edge = edge;
        }
    }

    /** Draws every place, far ones first. Goes under the rest of Vantage's HUD, and is drawn fresh each frame so it keeps still in the world. */
    public static void draw(Gfx g) {
        if (!ENABLED.on() || vantage.remote.Hub.blockedAll()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || vantage.session.SessionPlayer.active() != null || !Mc.cameraReady()) return;
        if (Mc.screen() instanceof vantage.ui.MenuScreen || Mc.screen() instanceof vantage.hud.HudEditorScreen) return;
        if (FIGHTS.on() && FightTracker.active() || list().isEmpty()) return;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        List<Mark> marks = marks(w, h, Mc.dimension(mc.level));
        for (int i = marks.size() - 1; i >= 0; i--) draw(g, mc.font, marks.get(i), w, h);
    }

    /** The markers to draw, nearest first, with those on one spot put together. */
    private static List<Mark> marks(int w, int h, String dimension) {
        Vec3 eye = Mc.cameraPos();
        Vector3fc ahead = Mc.cameraForward(), up = Mc.cameraUp(), left = Mc.cameraLeft();
        double scale = h / 2.0 / Math.tan(Math.toRadians(Zoom.worldFov()) / 2);
        List<Mark> found = new ArrayList<>();
        for (Point p : list()) {
            double[] at = p.hidden && p != tracked ? null : spot(p, dimension, NETHER.on());
            if (at == null) continue;
            double dx = at[0] - eye.x, dy = at[1] + 1.2 - eye.y, dz = at[2] - eye.z, distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            boolean way = p == tracked;
            if (!way && (NEAR.i() > 0 && distance < NEAR.i() || FAR.i() > 0 && distance > FAR.i())) continue;
            double depth = dx * ahead.x() + dy * ahead.y() + dz * ahead.z();
            double right = -(dx * left.x() + dy * left.y() + dz * left.z()), above = dx * up.x() + dy * up.y() + dz * up.z();
            boolean seen = depth > 0.05;
            float x = 0, y = 0, top = 0;
            if (seen) {
                x = (float) (w / 2.0 + right / depth * scale);
                y = (float) (h / 2.0 - above / depth * scale);
                seen = x > -40 && x < w + 40 && y > -20 && y < h + 20;
                // the beam rises 60 blocks; near the edge of the view its top can be behind you, then it runs off the screen
                double topDepth = depth + 60 * ahead.y();
                top = topDepth > 0.05 ? (float) (h / 2.0 - (above + 60 * up.y()) / topDepth * scale) : -10;
            }
            if (!seen && !EDGE.on() && !way) continue;
            if ((EDGE.on() || way) && (!seen || x < 14 || x > w - 14 || y < 26 || y > h - 26)) {
                double[] e = edge(right, above, w, h);
                found.add(new Mark(p, distance, (float) e[0], (float) e[1], 0, true));
            } else found.add(new Mark(p, distance, x, y, top, false));
        }
        found.sort(Comparator.comparingDouble(m -> m.distance));
        List<Mark> out = new ArrayList<>();
        for (Mark m : found) {
            Mark same = null;
            for (Mark o : out) if (Math.abs(o.x - m.x) < 9 && Math.abs(o.y - m.y) < 9) { same = o; break; }
            if (same != null) same.more++;
            else out.add(m);
        }
        return out;
    }

    /** Where the way to something off the screen meets the edge: {x, y}. */
    static double[] edge(double right, double above, int w, int h) {
        double rx = w / 2.0 - 14, ry = h / 2.0 - 26;
        double len = Math.max(Math.abs(right) / rx, Math.abs(above) / ry);
        if (len < 1e-9) return new double[]{w / 2.0, h / 2.0 + ry}; // straight behind you
        return new double[]{w / 2.0 + right / len, h / 2.0 - above / len};
    }

    private static void draw(Gfx g, Font f, Mark m, int w, int h) {
        float a = OPACITY.pct(), s = SIZE.pct();
        int color = 0xFF000000 | m.p.color;
        if (BEAM.on() && !m.edge) beam(g, m, color, a, h);
        g.push();
        g.translate(m.x, m.y);
        g.scale(s, s);
        // a diamond with a dark edge
        diamond(g, 5, Theme.fade(0xFF0B1018, a * 0.85f));
        diamond(g, 4, Theme.fade(color, a));
        diamond(g, 1, Theme.fade(0xFFFFFFFF, a));
        boolean looked = Math.abs(m.x - w / 2f) < 22 && Math.abs(m.y - h / 2f) < 22;
        String name = m.p == tracked || NAMES.i() == 0 || NAMES.i() == 1 && looked ? m.p.title() + (m.more > 0 ? " +" + m.more : "") : "";
        String far = DISTANCE.on() ? far(m.distance) : "";
        if (!name.isEmpty() || !far.isEmpty()) {
            int gap = name.isEmpty() || far.isEmpty() ? 0 : 4, nw = Theme.width(f, name), tw = nw + gap + Theme.width(f, far), x = -tw / 2;
            if (m.edge) x = Math.round(Math.max((4 - m.x) / s, Math.min((w - 4 - m.x) / s - tw, x)));
            Theme.box(g, x - 4, 8, tw + 8, 13, Theme.fade(0xFF0B1018, a * 0.6f));
            g.text(f, name, x, 11, Theme.fade(0xFFFFFFFF, a), false);
            g.text(f, far, x + nw + gap, 11, Theme.fade(Theme.mix(color, 0xFFFFFFFF, 0.35f), a), false);
        }
        g.pop();
    }

    private static void beam(Gfx g, Mark m, int color, float a, int h) {
        int bottom = Math.min(h, Math.round(m.y)), top = Math.max(-1, Math.round(m.top)), x = Math.round(m.x);
        if (top >= bottom) return;
        g.fillGradient(x - 1, top, x + 1, bottom, Theme.fade(color, 0.02f), Theme.fade(color, a * 0.55f));
    }

    private static void diamond(Gfx g, int r, int color) {
        for (int y = -r; y <= r; y++) {
            int half = r - Math.abs(y);
            g.fill(-half, y, half + 1, y + 1, color);
        }
    }
}
