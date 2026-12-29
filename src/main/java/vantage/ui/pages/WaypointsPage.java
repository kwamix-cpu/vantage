package vantage.ui.pages;

import net.minecraft.client.Minecraft;
import vantage.compat.Mc;
import vantage.config.Extras.Points;
import vantage.config.Option;
import vantage.tweaks.Waypoints;
import vantage.tweaks.Waypoints.Point;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The places you saved in this world or on this server (1.3.15-beta.9: a page of its own): the dimensions on the left, the places
 * in the middle, and the one you're changing on the right. How they all look is behind the gear.
 */
public final class WaypointsPage extends Page {
    private static Point open;
    /** One that was just added and still has the name it came with: what you type first replaces that. */
    private static Point unnamed;
    /** What's typed in each coordinate's box: it can be "" or "-" on the way to a number. */
    private static final String[] typed = new String[3];
    /** The dimension whose places are listed, or null for all. */
    private static String dimension;
    private static boolean settings;
    private static int sort;
    private static final String[] SORTS = {"Newest", "Nearest", "A to Z"};

    /** Opens the menu on this place with its name ready to type. */
    public static void show(Point p) {
        if (p == null) return;
        select(p);
        dimension = null;
        settings = false;
        Mc.setScreen(new MenuScreen(Pages.WAYPOINTS));
        nameIt(p);
    }

    /** Puts the cursor in the name of a new place. */
    private static void nameIt(Point p) {
        if (p == null) return;
        unnamed = p;
        Widgets.TextBox.focused = "points.name";
    }

    private static void rename(Point p, String v) {
        p.name = named(p.name, v, p == unnamed);
        unnamed = null;
        Waypoints.save();
    }

    static final int LONGEST = 32;

    /** The name after typing or pasting. On a new place, what's added takes the place of the name it came with. */
    static String named(String old, String v, boolean fresh) {
        if (fresh && v.length() > old.length() && v.startsWith(old)) v = v.substring(old.length());
        return v.length() > LONGEST ? v.substring(0, LONGEST) : v;
    }

    private static void select(Point p) {
        unnamed = null;
        open = p;
        if (p == null) return;
        typed[0] = String.valueOf(p.x);
        typed[1] = String.valueOf(p.y);
        typed[2] = String.valueOf(p.z);
    }

    @Override public String title() { return "Waypoints"; }

    @Override public Theme.Icon icon() { return Theme.Icon.MAP; }

    @Override public String subtitle() { return "Places you save, shown on your screen. Only you see them"; }

    @Override public boolean gone() { return vantage.remote.Locks.gone(Points.ENABLED); }

    @Override public boolean searchable() { return true; }

    /** The gear's settings, with a step back to the places. */
    @Override public List<String> path() { return settings ? List.of("Settings") : List.of(); }

    @Override public void up(int keep) { settings = false; }

    // ------------------------------------------------------------------ the left column

    @Override public List<Nav> nav(MenuScreen s) {
        List<Point> all = Waypoints.list();
        List<Nav> out = new ArrayList<>();
        out.add(at(s, "All", null, all.size()));
        Set<String> dims = new LinkedHashSet<>(List.of(Waypoints.OVERWORLD, Waypoints.NETHER_ID, Waypoints.END));
        for (Point p : all) dims.add(p.dimension);
        for (String d : dims) out.add(at(s, Waypoints.dimensionName(d), d, (int) all.stream().filter(p -> p.dimension.equals(d)).count()));
        return out;
    }

    private static Nav at(MenuScreen s, String name, String d, int n) {
        return new Nav(name, n == 0 ? null : String.valueOf(n), null, !settings && Objects.equals(d, dimension), () -> { dimension = d; settings = false; s.fresh(); });
    }

    @Override public Tool navButton() {
        return Minecraft.getInstance().level == null ? null : new Tool(Theme.Icon.PLUS, "Add this place", false, () -> {
            select(Waypoints.addHere());
            dimension = null;
            settings = false;
            if (Mc.screen() instanceof MenuScreen s) s.fresh();
            nameIt(open);
        });
    }

    @Override public List<Tool> tools(MenuScreen s) {
        List<Tool> out = new ArrayList<>();
        if (!settings && Minecraft.getInstance().level != null && vantage.config.Extras.Maps.ENABLED.on())
            out.add(new Tool(Theme.Icon.LAND, "Open the world map", false, vantage.map.WorldMapScreen::open));
        if (!settings && Minecraft.getInstance().level != null) {
            out.add(new Tool(Theme.Icon.SORT, "Sort: " + SORTS[sort], false, () -> { sort = (sort + 1) % SORTS.length; s.requestRebuild(); }));
            out.add(new Tool(Theme.Icon.PAGE, "Paste a waypoint someone sent you", false, () -> paste(s)));
        }
        if (!settings) out.add(new Tool(Theme.Icon.GEAR, "How waypoints look and when they show", false, () -> { settings = true; s.fresh(); }));
        return out;
    }

    private static void paste(MenuScreen s) {
        Point p = Waypoints.read(Minecraft.getInstance().keyboardHandler.getClipboard(), Mc.dimension(Minecraft.getInstance().level));
        if (p == null) { s.toast("Copy something like \"Base 120 64 -30\" first."); return; }
        p.color = Theme.PALETTE[Waypoints.list().size() * 5 % Theme.PALETTE.length];
        select(Waypoints.add(p));
        dimension = null;
        s.fresh();
    }

    // ------------------------------------------------------------------ the places

    @Override public void build(MenuScreen s, Layout l) {
        l.tight();
        if (settings) {
            options(l, "Waypoints", Points.ENABLED, Points.DEATH);
            options(l, "Where they show", Points.EDGE, Points.NETHER, Points.FIGHTS, Points.NEAR, Points.FAR);
            options(l, "Look", Points.DISTANCE, Points.BEAM, Points.NAMES, Points.SIZE, Points.OPACITY);
            return;
        }
        List<Point> all = Waypoints.list();
        if (open != null && !all.contains(open)) open = null;   // an empty List.of() throws when asked for null
        if (!Points.ENABLED.on()) l.add(new Widgets.ActionRow("Waypoints are off", "They don't show on your screen", "Turn on", true, () -> { Points.ENABLED.set(true); s.requestRebuild(); }));
        List<Point> shown = new ArrayList<>(all);
        if (dimension != null) shown.removeIf(p -> !p.dimension.equals(dimension));
        if (sort == 1) shown.sort(Comparator.comparingDouble(p -> { Double d = Waypoints.away(p); return d == null ? Double.MAX_VALUE : d; }));
        if (sort == 2) shown.sort(Comparator.comparing(Point::title, String.CASE_INSENSITIVE_ORDER));
        for (Point p : shown) l.add(new Row(p, s));
        if (shown.isEmpty()) l.add(Minecraft.getInstance().level == null
                ? new MoreWidgets.Empty(Theme.Icon.MAP, "Join a world first", "Every world and server keeps its own waypoints.")
                : new MoreWidgets.Empty(Theme.Icon.MAP, "No waypoints here yet", "Stand somewhere you want to find again and press Add this place."));
    }

    private static void options(Layout l, String title, Option<?>... options) {
        l.card(title);
        for (Option<?> o : options) l.add(Widgets.option(o));
        l.end();
    }

    /** The one you're changing, on the right. */
    @Override public int sideWidth() { return settings || open == null || !Waypoints.list().contains(open) ? 0 : 176; }

    @Override public void buildSide(MenuScreen s, Layout l) {
        Point p = open;
        l.tight();
        l.add(new Widgets.Heading("Edit waypoint", null));
        l.add(new Widgets.TextBox("points.name", "Name", () -> p.name, v -> rename(p, v), LONGEST * 2, null));
        l.row(number("X", 0, v -> p.x = v), number("Y", 1, v -> p.y = v), number("Z", 2, v -> p.z = v));
        l.add(new Swatches(() -> p.color, v -> { p.color = v; Waypoints.save(); }));
        l.add(new Widgets.CycleRow("", () -> Waypoints.dimensionName(p.dimension), d -> { p.dimension = next(p.dimension, d); Waypoints.save(); s.requestRebuild(); }));
        l.add(new Widgets.Button("Move it here", Theme.Icon.MOVE, false, () -> {
            Waypoints.moveHere(p);
            Waypoints.save();
            select(p);
            s.requestRebuild();
        }));
        l.add(new Widgets.Button("Copy to share", Theme.Icon.PAGE, false, () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(Waypoints.share(p));
            s.toast("Copied. Anyone with Overglow can paste it here.");
        }));
        l.row(new Widgets.Button("Delete", Theme.Icon.TRASH, false, () -> {
            Waypoints.remove(p);
            select(null);
            s.toast(p.title() + " is gone.");
            s.requestRebuild();
        }), new Widgets.Button("Done", Theme.Icon.CHECK, true, () -> { select(null); s.requestRebuild(); }));
    }

    private static String next(String dimension, int step) {
        List<String> all = List.of(Waypoints.OVERWORLD, Waypoints.NETHER_ID, Waypoints.END);
        return all.get(Math.floorMod(Math.max(0, all.indexOf(dimension)) + step, all.size()));
    }

    private static Widgets.TextBox number(String name, int i, IntConsumer set) {
        return new Widgets.TextBox("points." + name, name, () -> typed[i], v -> {
            if (!v.matches("-?\\d{0,8}")) return;
            typed[i] = v;
            if (v.isEmpty() || v.equals("-")) return;
            set.accept(Integer.parseInt(v));
            Waypoints.save();
        }, 9, null);
    }

    /** One saved place: its colour, name, where it is and how far. Click to change it; the eye shows or hides it. */
    private static final class Row extends Widget {
        private final Point p;
        private final MenuScreen s;

        Row(Point p, MenuScreen s) {
            super(32);
            this.p = p;
            this.s = s;
        }

        @Override public String words() { return p.title() + " " + p.x + " " + p.y + " " + p.z + " " + Waypoints.dimensionName(p.dimension); }

        private boolean overEye(Ctx c) { return Theme.inside(c.mx, c.my, x + w - 28, y, 28, h); }

        @Override public void render(Ctx c) {
            boolean on = p == open;
            int fill = hoverColor(c, Theme.ROW, Theme.ROW_HOVER);
            Theme.box(c.g, x, y, w, h, on ? Theme.alpha(Theme.accent(), 0x30) : fill);
            Theme.box(c.g, x + 10, y + 9, 14, 14, Theme.fade(0xFF000000 | p.color, p.hidden ? 0.4f : 1f));
            Theme.icon(c.g, Theme.Icon.MAP, x + 13, y + 12, 0xD0000000);
            Double away = Waypoints.away(p);
            String far = away == null ? "" : Waypoints.far(away);
            int right = x + w - 36;
            Theme.right(c.g, c.font, far, right, y + 12, Theme.LABEL);
            int room = right - Theme.width(c.font, far) - 8 - (x + 34);
            Theme.text(c.g, c.font, Theme.fit(c.font, p.title(), room), x + 34, y + 7, p.hidden ? Theme.DIM : Theme.TEXT);
            Theme.small(c.g, c.font, p.x + ", " + p.y + ", " + p.z + "  " + Waypoints.dimensionName(p.dimension), x + 34, y + 19, Theme.DIM);
            Theme.icon(c.g, p.hidden ? Theme.Icon.EYE_OFF : Theme.Icon.EYE, x + w - 20, y + 12, overEye(c) ? Theme.TEXT : p.hidden ? Theme.DIM : Theme.LABEL);
        }

        @Override public String tooltip(Ctx c) { return overEye(c) ? p.hidden ? "Hidden. Click to show it" : "Click to hide it" : null; }

        @Override public boolean click(Ctx c, int button) {
            if (button != 0) return false;
            clickSound();
            if (overEye(c)) {
                p.hidden = !p.hidden;
                Waypoints.save();
                return true;
            }
            select(p == open ? null : p);
            Widgets.TextBox.focused = null;
            s.requestRebuild();
            return true;
        }
    }

    /** The palette as one row of colours to pick from. */
    private static final class Swatches extends Widget {
        private static final int STEP = 16;
        private final IntSupplier get;
        private final IntConsumer set;

        Swatches(IntSupplier get, IntConsumer set) {
            super(16);
            this.get = get;
            this.set = set;
        }

        private int perLine() { return Math.max(1, w / STEP); }

        @Override public void measure(net.minecraft.client.gui.Font f) { h = ((Theme.PALETTE.length + perLine() - 1) / perLine()) * STEP; }

        @Override public void render(Ctx c) {
            for (int i = 0; i < Theme.PALETTE.length; i++) {
                int bx = x + i % perLine() * STEP, by = y + i / perLine() * STEP, color = Theme.PALETTE[i];
                boolean on = (get.getAsInt() & 0xFFFFFF) == (color & 0xFFFFFF);
                if (on || Theme.inside(c.mx, c.my, bx, by, STEP, STEP)) Theme.box(c.g, bx, by, 14, 14, on ? 0xFFFFFFFF : Theme.BORDER_HOT);
                Theme.box(c.g, bx + 1, by + 1, 12, 12, color);
            }
        }

        @Override public boolean click(Ctx c, int button) {
            if (button != 0) return false;
            for (int i = 0; i < Theme.PALETTE.length; i++) {
                if (!Theme.inside(c.mx, c.my, x + i % perLine() * STEP, y + i / perLine() * STEP, STEP, STEP)) continue;
                set.accept(Theme.PALETTE[i]);
                clickSound();
                return true;
            }
            return false;
        }
    }
}
