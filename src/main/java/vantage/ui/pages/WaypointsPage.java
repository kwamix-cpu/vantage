package vantage.ui.pages;

import net.minecraft.client.Minecraft;
import vantage.compat.Mc;
import vantage.config.Extras.Points;
import vantage.config.Option;
import vantage.tweaks.Waypoints;
import vantage.tweaks.Waypoints.Point;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** The places you saved in this world or on this server, the one you're changing, and how they all look. */
public final class WaypointsPage extends Page {
    private static final int SHOWN = 8;
    private static Point open;
    /** What's typed in each coordinate's box: it can be "" or "-" on the way to a number. */
    private static final String[] typed = new String[3];
    private static int from;

    /** Opens the menu on this place with its name ready to type. */
    public static void show(Point p) {
        if (p == null) return;
        select(p);
        Widgets.TextBox.focused = "points.name";
        from = 0;
        Mc.setScreen(new MenuScreen(new WaypointsPage()));
    }

    private static void select(Point p) {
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

    @Override public void build(MenuScreen s, Layout l) {
        List<Point> all = Waypoints.list();
        boolean world = Minecraft.getInstance().level != null;
        if (!all.contains(open)) open = null;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];

        a.card("Your waypoints", all.isEmpty() ? null : String.valueOf(all.size()));
        if (!world) a.add(new Widgets.Note(() -> "Join a world or server to see and add its waypoints."));
        else {
            a.row(new Widgets.Button("Add this place", Theme.Icon.MAP, true, () -> {
                select(Waypoints.addHere());
                Widgets.TextBox.focused = "points.name";
                from = 0;
                s.requestRebuild();
            }), new Widgets.Button("Paste one", Theme.Icon.PAGE, false, () -> {
                Point p = Waypoints.read(Minecraft.getInstance().keyboardHandler.getClipboard(), Mc.dimension(Minecraft.getInstance().level));
                if (p == null) { s.toast("Copy something like \"Base 120 64 -30\" first."); return; }
                p.color = Theme.PALETTE[all.size() * 5 % Theme.PALETTE.length];
                select(Waypoints.add(p));
                from = 0;
                s.requestRebuild();
            }));
            if (all.isEmpty()) a.add(new Widgets.Note(() -> "Nothing saved here yet. Press the Add a waypoint key anywhere to save where you stand."));
            from = Math.max(0, Math.min(from, (all.size() - 1) / SHOWN * SHOWN));
            for (int i = from; i < Math.min(all.size(), from + SHOWN); i++) a.add(new Row(all.get(i), s));
            if (all.size() > SHOWN) a.row(
                    new Widgets.Button("Newer", null, false, () -> { from -= SHOWN; s.requestRebuild(); }),
                    new Widgets.Button("Older", null, false, () -> { if (from + SHOWN < all.size()) from += SHOWN; s.requestRebuild(); }));
        }
        a.end();

        if (open != null) editor(s, b);
        options(a, "Where they show", Points.EDGE, Points.NETHER, Points.NEAR, Points.FAR, Points.FIGHTS);
        options(b, "Waypoints", Points.ENABLED, Points.DEATH);
        options(b, "Look", Points.NAMES, Points.DISTANCE, Points.BEAM, Points.SIZE, Points.OPACITY);
        l.join(a, b);
    }

    private static void options(Layout l, String title, Option<?>... options) {
        l.card(title);
        for (Option<?> o : options) l.add(Widgets.option(o));
        l.end();
    }

    private static void editor(MenuScreen s, Layout l) {
        Point p = open;
        l.card("Edit " + p.name);
        l.add(new Widgets.TextBox("points.name", "Name", () -> p.name, v -> { p.name = v; Waypoints.save(); }, 32, null));
        l.add(new Widgets.Note(() -> "X, Y (height) and Z:"));
        l.row(number("X", 0, v -> p.x = v), number("Y", 1, v -> p.y = v), number("Z", 2, v -> p.z = v));
        l.add(new Swatches(() -> p.color, v -> { p.color = v; Waypoints.save(); }));
        l.add(new Widgets.CycleRow("Dimension", () -> Waypoints.dimensionName(p.dimension), d -> { p.dimension = next(p.dimension, d); Waypoints.save(); }));
        l.add(new Widgets.SwitchRow("Shown", "Turn off to keep it without seeing it", () -> !p.hidden, () -> { p.hidden = !p.hidden; Waypoints.save(); }));
        l.row(new Widgets.Button("Move it here", Theme.Icon.MOVE, false, () -> {
            Waypoints.moveHere(p);
            Waypoints.save();
            select(p);
            s.requestRebuild();
        }), new Widgets.Button("Copy", Theme.Icon.PAGE, false, () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(Waypoints.share(p));
            s.toast("Copied. Anyone with Vantage can paste it here.");
        }), new Widgets.Button("Delete", null, false, () -> {
            Waypoints.remove(p);
            select(null);
            s.toast(p.name + " is gone.");
            s.requestRebuild();
        }));
        l.end();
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

    /** One saved place: its colour, name and where it is. Click to change it; the switch shows or hides it. */
    private static final class Row extends Widget {
        private final Point p;
        private final MenuScreen s;

        Row(Point p, MenuScreen s) {
            super(26);
            this.p = p;
            this.s = s;
        }

        private boolean overSwitch(Ctx c) { return Theme.inside(c.mx, c.my, x + w - 36, y, 36, h); }

        @Override public void render(Ctx c) {
            boolean on = p == open;
            Theme.frame(c.g, x, y, w, h, hoverColor(c, Theme.ROW, Theme.ROW_HOVER), on ? Theme.alpha(Theme.accent(), 0xB0) : Theme.BORDER);
            Theme.box(c.g, x + 8, y + 8, 10, 10, 0xFF000000 | p.color);
            Theme.text(c.g, c.font, Theme.fit(c.font, p.name, w - 70), x + 26, y + 4, p.hidden ? Theme.LABEL : Theme.TEXT);
            Theme.small(c.g, c.font, p.x + ", " + p.y + ", " + p.z + " · " + Waypoints.dimensionName(p.dimension), x + 26, y + 16, Theme.LABEL);
            Widgets.switchKnob(c.g, x + w - 32, y + 7, p.hidden ? 0 : 1, true);
        }

        @Override public boolean click(Ctx c, int button) {
            if (button != 0) return false;
            clickSound();
            if (overSwitch(c)) {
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
