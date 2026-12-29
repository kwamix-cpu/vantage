package vantage.map;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.compat.VScreen;
import vantage.config.Extras;
import vantage.remote.Community;
import vantage.tweaks.Waypoints;
import vantage.tweaks.Waypoints.Point;
import vantage.ui.Logo;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The world map (2.0.0): everywhere you've been in this world, with your waypoints and party. Drag to move, scroll to zoom. */
public final class WorldMapScreen extends VScreen {
    private static final int TOP = 32, SIDE = 178, ROW = 24;
    private static final double LEAST = 0.35, MOST = 8;
    /** Pixels for a block; kept while the game runs. */
    private static double zoom = 1.5;

    private double cx, cz;
    private String dimension;
    private Point selected;
    private double grabX, grabZ, downX, downY;
    private boolean grabbed, moved;
    private String query = "", note;
    private long noteAt;
    private int scroll;
    private final Widget.Ctx ctx = new Widget.Ctx();
    private final Widgets.TextBox search = new Widgets.TextBox("map.search", "A waypoint, or X and Z", () -> query, v -> query = v, 40, Theme.Icon.SEARCH);

    private record Hot(int x, int y, int w, int h, Runnable action) {}

    private final List<Hot> hots = new ArrayList<>();

    public WorldMapScreen() {
        super(Component.literal("World map"));
        var mc = Minecraft.getInstance();
        dimension = mc.level == null ? Waypoints.OVERWORLD : Mc.dimension(mc.level);
        findMe();
    }

    /** Opens it, when you're in a world and it's yours to use. */
    public static void open() {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null && WorldMap.place() != null && Extras.Maps.ENABLED.on() && !vantage.remote.Hub.blockedAll()) Mc.setScreen(new WorldMapScreen());
    }

    private void findMe() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        dimension = Mc.dimension(mc.level);
        cx = mc.player.getX();
        cz = mc.player.getZ();
    }

    private void go(Point p) {
        dimension = p.dimension;
        cx = p.x + 0.5;
        cz = p.z + 0.5;
        selected = p;
    }

    private boolean here() { var l = Minecraft.getInstance().level; return l != null && dimension.equals(Mc.dimension(l)); }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void onClose() {
        Widgets.TextBox.focused = null;
        Mc.setScreen(null);
    }

    private int mapW() { return width - SIDE; }

    private float sx(double x) { return (float) ((x - cx) * zoom + mapW() / 2.0); }

    private float sy(double z) { return (float) ((z - cz) * zoom + (height + TOP) / 2.0); }

    private double blockX(double sx) { return (sx - mapW() / 2.0) / zoom + cx; }

    private double blockZ(double sy) { return (sy - (height + TOP) / 2.0) / zoom + cz; }

    // ------------------------------------------------------------------ drawing

    @Override protected void drawBackground(Gfx g, int mx, int my, float delta) { g.fill(0, 0, width, height, 0xFF0A111C); }

    @Override protected void draw(Gfx g, int mx, int my, float delta) {
        hots.clear();
        ctx.g = g;
        ctx.font = font;
        ctx.mx = mx;
        ctx.my = my;
        ctx.dt = 0.016f;
        g.enableScissor(0, TOP, mapW(), height);
        land(g);
        marks(g, mx, my);
        g.disableScissor();
        corner(g, mx, my);
        side(g, mx, my);
        top(g, mx, my);
        if (note != null && System.currentTimeMillis() - noteAt < 3500) {
            int w = Theme.width(font, note) + 20;
            Theme.frame(g, (mapW() - w) / 2, TOP + 10, w, 20, 0xF20E1724, Theme.BORDER_HOT);
            Theme.centered(g, font, note, mapW() / 2, TOP + 16, Theme.TEXT);
        }
    }

    private void say(String s) { note = s; noteAt = System.currentTimeMillis(); }

    private void land(Gfx g) {
        String place = WorldMap.place();
        if (place == null) return;
        int x0 = (int) Math.floor(blockX(0)) >> 8, x1 = (int) Math.floor(blockX(mapW())) >> 8, z0 = (int) Math.floor(blockZ(TOP)) >> 8, z1 = (int) Math.floor(blockZ(height)) >> 8;
        // snapped to the screen's own pixels, so two pictures never leave a gap between them
        double real = Minecraft.getInstance().getWindow().getGuiScale();
        double left = Math.round(sx(0) * real) / real, up = Math.round(sy(0) * real) / real;
        for (int z = z0; z <= z1; z++)
            for (int x = x0; x <= x1; x++) {
                var tex = WorldMap.region(place, dimension, x, z).texture();
                if (tex == null) continue;
                g.push();
                g.translate((float) (left + x * 256.0 * zoom), (float) (up + z * 256.0 * zoom));
                g.scale((float) zoom, (float) zoom);
                g.blit(tex, 0, 0, 256, 256, 0, 0, 256, 256, 256, 256, 0xFFFFFFFF);
                g.pop();
            }
        // a faint grid, a line every chunk from close by and every 16 chunks from far away
        int step = zoom >= 3 ? 16 : 256;
        for (long x = (long) Math.floor(blockX(0) / step) * step; sx(x) < mapW(); x += step) g.fill(Math.round(sx(x)), TOP, Math.round(sx(x)) + 1, height, 0x12FFFFFF);
        for (long z = (long) Math.floor(blockZ(TOP) / step) * step; sy(z) < height; z += step) g.fill(0, Math.round(sy(z)), mapW(), Math.round(sy(z)) + 1, 0x12FFFFFF);
    }

    private Point pointAt(double mx, double my) {
        if (my < TOP || mx >= mapW()) return null;
        Point best = null;
        double near = 9 * 9;
        for (Point p : Waypoints.list()) {
            double[] at = Waypoints.spot(p, dimension, false);
            if (at == null) continue;
            double dx = sx(at[0]) - mx, dy = sy(at[2]) - my, d = dx * dx + dy * dy;
            if (d < near) { near = d; best = p; }
        }
        return best;
    }

    private void marks(Gfx g, int mx, int my) {
        var mc = Minecraft.getInstance();
        Point hot = pointAt(mx, my);
        for (Point p : Waypoints.list()) {
            double[] at = Waypoints.spot(p, dimension, false);
            if (at == null) continue;
            float x = sx(at[0]), y = sy(at[2]);
            if (x < -60 || x > mapW() + 60 || y < TOP - 20 || y > height + 20) continue;
            MinimapHud.diamond(g, x, y, p == selected || p == hot ? 1.7f : 1.3f, Theme.fade(0xFF000000 | p.color, p.hidden ? 0.5f : 1));
            tag(g, p.title(), x, y + 10, p == selected ? Theme.TEXT : Theme.LABEL);
        }
        if (!here() || mc.player == null) return;
        for (Community.Member m : Community.party()) {
            var p = mc.level.getPlayerByUUID(m.id());
            if (p == null || p == mc.player) continue;
            int x = Math.round(sx(p.getX())), y = Math.round(sy(p.getZ()));
            Theme.box(g, x - 7, y - 7, 14, 14, Theme.accent());
            if (p instanceof net.minecraft.client.player.AbstractClientPlayer a) g.face(a.getSkin(), x - 6, y - 6, 12);
            tag(g, m.name(), x, y + 10, Theme.TEXT);
        }
        MapArrow.draw(g, sx(mc.player.getX()), sy(mc.player.getZ()), 18, mc.player.getYRot());
    }

    private void tag(Gfx g, String s, float x, float y, int color) {
        int w = Theme.width(font, s), tx = Math.round(x - w / 2f), ty = Math.round(y);
        Theme.box(g, tx - 4, ty - 2, w + 8, 12, 0xB00A111C);
        Theme.text(g, font, s, tx, ty, color);
    }

    private void button(Gfx g, int mx, int my, int x, int y, int w, int h, String text, Theme.Icon icon, boolean primary, Runnable action) {
        boolean hot = Theme.inside(mx, my, x, y, w, h);
        Theme.frame(g, x, y, w, h, primary ? hot ? Theme.lighten(Theme.accent()) : Theme.accent() : hot ? Theme.ROW_HOVER : Theme.CONTROL, primary ? 0 : hot ? Theme.BORDER_HOT : Theme.BORDER);
        int c = primary ? Theme.onAccent() : hot ? Theme.TEXT : Theme.LABEL, tw = text == null ? 0 : Theme.width(font, text), all = tw + (icon == null ? 0 : 8) + (icon != null && text != null ? 5 : 0), tx = x + (w - all) / 2;
        if (icon != null) { Theme.icon(g, icon, tx, y + (h - 8) / 2, c); tx += 13; }
        if (text != null) Theme.textFlat(g, font, text, tx, y + (h - 8) / 2, c);
        hots.add(new Hot(x, y, w, h, action));
    }

    private void top(Gfx g, int mx, int my) {
        g.fill(0, 0, width, TOP, 0xFF0E1724);
        g.fill(0, TOP - 1, width, TOP, Theme.LINE);
        Logo.draw(g, 9, 6, 19, 1);
        int x = 9 + Logo.widthFor(19) + 8;
        Theme.text(g, font, "World map", x, 12, Theme.TEXT);
        x += Theme.width(font, "World map") + 14;
        String d = Waypoints.dimensionName(dimension);
        int dw = Theme.width(font, d) + 30;
        button(g, mx, my, x, 7, dw, 18, d, Theme.Icon.SWAP, false, () -> {
            dimension = next(dimension);
            var level = Minecraft.getInstance().level;
            if (here()) findMe();
            else if (level != null && dimension.equals(Waypoints.NETHER_ID)) { cx /= 8; cz /= 8; }
            else if (dimension.equals(Waypoints.END)) { cx = 0; cz = 0; }
        });
        x += dw + 8;
        int right = width - 9 - 18;
        button(g, mx, my, right, 7, 18, 18, null, Theme.Icon.CLOSE, false, this::onClose);
        right -= 8 + 66;
        button(g, mx, my, right, 7, 66, 18, "Find me", Theme.Icon.CROSSHAIR, false, this::findMe);
        search.x = x;
        search.y = 7;
        search.w = Math.min(170, right - x - 8);
        if (search.w > 60) search.render(ctx);
    }

    private static String next(String d) {
        List<String> all = List.of(Waypoints.OVERWORLD, Waypoints.NETHER_ID, Waypoints.END);
        return all.get((all.indexOf(d) + 1) % 3);
    }

    /** Zoom buttons, and the block under the mouse. */
    private void corner(Gfx g, int mx, int my) {
        Theme.box(g, 9, height - 27, 18, 18, 0xFF0E1724);
        Theme.box(g, 30, height - 27, 18, 18, 0xFF0E1724);
        button(g, mx, my, 9, height - 27, 18, 18, null, Theme.Icon.MINUS, false, () -> zoomTo(zoom / 1.5, mapW() / 2.0, (height + TOP) / 2.0));
        button(g, mx, my, 30, height - 27, 18, 18, null, Theme.Icon.PLUS, false, () -> zoomTo(zoom * 1.5, mapW() / 2.0, (height + TOP) / 2.0));
        if (mx >= mapW() || my < TOP || Extras.Stream.ENABLED.on() && Extras.Stream.COORDS.on()) return;
        String t = "X " + (int) Math.floor(blockX(mx)) + "  Z " + (int) Math.floor(blockZ(my)) + "   Right-click to save a waypoint";
        Theme.box(g, 53, height - 26, Theme.width(font, t) + 12, 16, 0xC00A111C);
        Theme.text(g, font, t, 59, height - 22, Theme.LABEL);
    }

    private List<Point> listed() {
        List<Point> l = new ArrayList<>(Waypoints.list());
        String q = query.strip().toLowerCase(Locale.ROOT);
        if (!q.isEmpty() && xz(q) == null) l.removeIf(p -> !p.title().toLowerCase(Locale.ROOT).contains(q));
        l.sort(Comparator.comparing((Point p) -> !p.dimension.equals(dimension)).thenComparingDouble(p -> { Double d = Waypoints.away(p); return d == null ? 1e9 : d; }));
        return l;
    }

    private void side(Gfx g, int mx, int my) {
        int x = mapW(), y = TOP, in = x + 9, w = SIDE - 18;
        g.fill(x, y, width, height, 0xFF0E1724);
        g.fill(x, y, x + 1, height, Theme.LINE);
        if (selected != null && !Waypoints.list().contains(selected)) selected = null;
        y += 10;
        if (selected != null) {
            Point p = selected;
            Theme.frame(g, in, y, w, 94, Theme.ROW, Theme.BORDER);
            MinimapHud.diamond(g, in + 13, y + 15, 1.3f, 0xFF000000 | p.color);
            Double away = Waypoints.away(p);
            String far = away == null ? Waypoints.dimensionName(p.dimension) : Waypoints.far(away);
            Theme.right(g, font, far, in + w - 8, y + 11, Theme.LABEL);
            Theme.text(g, font, Theme.fit(font, p.title(), w - 38 - Theme.width(font, far)), in + 24, y + 11, Theme.TEXT);
            Theme.small(g, font, "X " + p.x + "  Y " + p.y + "  Z " + p.z, in + 24, y + 24, Theme.DIM);
            boolean on = Waypoints.tracked == p;
            button(g, mx, my, in + 8, y + 40, w - 16, 20, on ? "Stop showing the way" : "Show the way", Theme.Icon.MAP, !on, () -> {
                Waypoints.tracked = on ? null : p;
                if (!on) { Extras.Points.ENABLED.set(true); say(p.title() + " now stays on your screen until you're there."); }
            });
            int half = (w - 22) / 2;
            button(g, mx, my, in + 8, y + 66, half, 18, "Edit", Theme.Icon.BRUSH, false, () -> vantage.ui.pages.WaypointsPage.show(p));
            button(g, mx, my, in + 14 + half, y + 66, half, 18, "Copy", Theme.Icon.PAGE, false, () -> {
                Minecraft.getInstance().keyboardHandler.setClipboard(Waypoints.share(p));
                say("Copied. Anyone with Overglow can paste it.");
            });
            y += 106;
        }
        List<Community.Member> party = Community.party();
        int foot = party.isEmpty() ? 0 : 20 + 16 * Math.min(5, party.size());
        List<Point> list = listed();
        Theme.text(g, font, "Waypoints", in, y + 4, Theme.TEXT);
        button(g, mx, my, in + w - 50, y, 50, 16, "Add", Theme.Icon.PLUS, false, () -> { selected = Waypoints.addHere(); findMe(); });
        y += 22;
        int end = height - 8 - foot;
        scroll = Math.max(0, Math.min(scroll, list.size() * ROW - (end - y)));
        g.enableScissor(x, y, width, Math.max(y, end));
        for (int i = 0; i < list.size(); i++) {
            Point p = list.get(i);
            int ry = y + i * ROW - scroll;
            if (ry + ROW < y || ry > end) continue;
            boolean hot = my >= y && my < end && Theme.inside(mx, my, in - 4, ry, w + 8, ROW - 2);
            if (hot || p == selected) Theme.box(g, in - 4, ry, w + 8, ROW - 2, p == selected ? Theme.CONTROL : Theme.ROW);
            MinimapHud.diamond(g, in + 6, ry + 11, 1, 0xFF000000 | p.color);
            Double away = Waypoints.away(p);
            String far = away == null ? Waypoints.dimensionName(p.dimension) : Waypoints.far(away);
            Theme.right(g, font, far, in + w, ry + 7, Theme.DIM);
            Theme.text(g, font, Theme.fit(font, p.title(), w - 24 - Theme.width(font, far)), in + 16, ry + 7, p.hidden ? Theme.DIM : Theme.TEXT);
            int from = Math.max(y, ry), to = Math.min(end, ry + ROW - 2);
            if (to > from) hots.add(new Hot(in - 4, from, w + 8, to - from, () -> go(p)));
        }
        g.disableScissor();
        if (list.isEmpty()) {
            int ty = y + 2;
            for (String s : Theme.wrap(font, query.isBlank() ? "Right-click the map to save a place, or press Add where you stand." : "No waypoint is called that.", w)) {
                Theme.text(g, font, s, in, ty, Theme.DIM);
                ty += 12;
            }
        }
        if (foot == 0) return;
        y = height - foot;
        g.fill(in, y - 4, in + w, y - 3, Theme.LINE);
        Theme.text(g, font, "Party", in, y + 2, Theme.TEXT);
        y += 16;
        var level = Minecraft.getInstance().level;
        for (int i = 0; i < Math.min(5, party.size()); i++, y += 16) {
            var m = party.get(i);
            var p = level == null ? null : level.getPlayerByUUID(m.id());
            Theme.statusDot(g, in + 4, y + 5, p != null ? Theme.GOOD : Theme.DIM);
            Theme.text(g, font, Theme.fit(font, m.name(), w - 60), in + 13, y + 1, p != null ? Theme.TEXT : Theme.DIM);
            var you = Minecraft.getInstance().player;
            Theme.right(g, font, p == null || you == null ? "Not near you" : p == you ? "You" : Waypoints.far(Math.sqrt(you.distanceToSqr(p))), in + w, y + 1, Theme.DIM);
            if (p != null) hots.add(new Hot(in, y - 2, w, 14, () -> { findMe(); cx = p.getX(); cz = p.getZ(); }));
        }
    }

    // ------------------------------------------------------------------ input

    /** "120 -340", "120, 64, -340" or "x 120 z -340": the first and last number. Null for anything else. */
    static double[] xz(String s) {
        var m = java.util.regex.Pattern.compile("-?\\d{1,8}").matcher(s);
        List<Integer> n = new ArrayList<>();
        while (m.find()) n.add(Integer.parseInt(m.group()));
        if (n.size() < 2 || n.size() > 3 || !s.replaceAll("(?i)[-\\d\\s,;/:xyz.]", "").isEmpty()) return null;
        return new double[]{n.get(0) + 0.5, n.get(n.size() - 1) + 0.5};
    }

    private void zoomTo(double to, double mx, double my) {
        double bx = blockX(mx), bz = blockZ(my);
        zoom = Math.max(LEAST, Math.min(MOST, to));
        cx += bx - blockX(mx);
        cz += bz - blockZ(my);
    }

    @Override protected boolean onClick(double mx, double my, int b, boolean doubled) {
        ctx.mx = (int) mx;
        ctx.my = (int) my;
        if (search.over(ctx) && search.w > 60) return search.click(ctx, b);
        Widgets.TextBox.focused = null;
        if (b == 0) for (int i = hots.size() - 1; i >= 0; i--) {
            Hot h = hots.get(i);
            if (Theme.inside(mx, my, h.x, h.y, h.w, h.h)) { Widget.clickSound(); h.action.run(); return true; }
        }
        if (mx >= mapW() || my < TOP) return true;
        if (b == 1) {
            var p = Waypoints.addHere();
            if (p == null) return true;
            p.x = (int) Math.floor(blockX(mx));
            p.z = (int) Math.floor(blockZ(my));
            p.dimension = dimension;
            var l = Minecraft.getInstance().level;
            if (here() && l.getChunkSource().hasChunk(p.x >> 4, p.z >> 4)) p.y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, p.x, p.z);
            Waypoints.save();
            selected = p;
            return true;
        }
        grabbed = true;
        moved = false;
        grabX = blockX(mx);
        grabZ = blockZ(my);
        downX = mx;
        downY = my;
        return true;
    }

    @Override protected boolean onDrag(double mx, double my, int b, double dx, double dy) {
        if (!grabbed) return false;
        if (Math.abs(mx - downX) + Math.abs(my - downY) > 3) moved = true;
        if (!moved) return true;
        cx += grabX - blockX(mx);
        cz += grabZ - blockZ(my);
        return true;
    }

    @Override protected boolean onRelease(double mx, double my, int b) {
        if (!grabbed) return false;
        grabbed = false;
        if (!moved) selected = pointAt(mx, my);
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double x, double y) {
        if (mx >= mapW()) scroll -= (int) Math.round(y * ROW);
        else if (y != 0) zoomTo(zoom * Math.pow(1.25, y), mx, my);
        return true;
    }

    @Override protected boolean onKey(int key) {
        if (Widgets.TextBox.focused != null) {
            if (key == 257 || key == 335) {
                double[] at = xz(query);
                List<Point> l = listed();
                if (at != null) { cx = at[0]; cz = at[1]; } else if (!query.isBlank() && !l.isEmpty()) go(l.get(0));
                else if (!query.isBlank()) say("No waypoint is called that.");
            }
            return search.key(ctx, key);
        }
        if (key == 256 || vantage.Binds.is(Waypoints.map, key)) { onClose(); return true; }
        return false;
    }

    @Override protected boolean onChar(int codepoint) { return search.typed(ctx, codepoint); }
}
