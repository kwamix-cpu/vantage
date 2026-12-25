package vantage.ui;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.Font;
import vantage.badge.Capes;
import vantage.remote.Live;

/** Widgets for what the owner makes: pictures, colour swatches, capes, bars and brackets (1.3.15-beta.4). */
public final class MoreWidgets {
    private MoreWidgets() {}

    /** "#RRGGBB" from hue, saturation and brightness. */
    public static String color(float hue, float sat, float val) { return Widgets.hex(Widgets.ColorPopover.fromHsv(hue, sat, val)); }

    /** Tiles under a heading (none for ""), three beside each other, or four when that fills the lines. */
    public static void tiles(Layout l, String heading, java.util.List<Widget> tiles) {
        if (tiles.isEmpty()) return;
        if (!heading.isEmpty()) l.add(new Widgets.Heading(heading, null));
        l.grid(tiles.size() % 4 == 0 && l.width() >= 400 ? 4 : 3, tiles);
        l.gap(4);
    }

    /** A big button for a place in the menu: icon, name, and small what's there. */
    public static final class Tile extends Widget {
        private final String name, what, key;
        private final Theme.Icon icon;
        private final Runnable click;
        private java.util.List<String> lines = java.util.List.of();

        public String key() { return key; }

        /** key is what the owner's menu edit mode hides it by ("page:Coach"), or null. */
        public Tile(String name, String what, Theme.Icon icon, String key, Runnable click) {
            super(48);
            this.name = name;
            this.what = what;
            this.icon = icon;
            this.key = key;
            this.click = click;
        }

        @Override public void measure(Font f) {
            java.util.List<String> out = new java.util.ArrayList<>();
            StringBuilder line = new StringBuilder();
            int room = (int) ((w - 18) / 0.76f);
            for (String word : MenuEdits.t(what).split(" ")) {
                if (!line.isEmpty() && Theme.width(f, line + " " + word) > room) { out.add(line.toString()); line.setLength(0); }
                line.append(line.isEmpty() ? "" : " ").append(word);
            }
            out.add(line.toString());
            lines = out.size() > 2 ? java.util.List.of(out.get(0), out.get(1) + "...") : out;
        }

        @Override public void render(Ctx c) {
            Theme.card(c.g, x, y, w, h, hoverColor(c, Theme.ROW, Theme.ROW_HOVER), over(c));
            Theme.icon(c.g, icon, x + 9, y + 9, Theme.accentSoft());
            MenuEdits.key(key);
            Theme.text(c.g, c.font, Theme.fit(c.font, name, w - 30), x + 22, y + 9, Theme.TEXT);
            MenuEdits.key(null);
            for (int i = 0; i < lines.size(); i++) Theme.small(c.g, c.font, lines.get(i), x + 9, y + 24 + i * 9, Theme.LABEL);
            if (key != null && MenuEdits.hidden(key)) Theme.small(c.g, c.font, "HIDDEN", x + w - 34, y + h - 9, Theme.WARN);
            else if (key != null && vantage.remote.Locks.marked(key)) Theme.small(c.g, c.font, "LOCKED", x + w - 34, y + h - 9, Theme.WARN);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            clickSound();
            click.run();
            return true;
        }
    }

    /** A picture from the Vantage repo, as wide as fits; nothing until it's loaded. */
    public static final class Picture extends Widget {
        private final String path;
        private final int maxH;

        public Picture(String path, int maxH) { super(1); this.path = path; this.maxH = maxH; }

        private Pictures.Pic pic() { return Pictures.get(path); }

        private float scale(Pictures.Pic p) { return Math.min(1f, Math.min((float) w / p.w(), (float) maxH / p.h())); }

        @Override public void measure(Font f) { Pictures.Pic p = pic(); h = p == null ? 1 : Math.round(p.h() * scale(p)); }

        @Override public void render(Ctx c) {
            Pictures.Pic p = pic();
            if (p == null) return;
            int pw = Math.round(p.w() * scale(p)), ph = Math.min(h, Math.round(p.h() * scale(p)));
            c.g.blit(p.id(), x + (w - pw) / 2, y, pw, ph, 0, 0, p.w(), p.h(), p.w(), p.h(), 0xFFFFFFFF);
        }
    }

    /** A colour to pick by clicking: named swatches, and "More" for any other colour. No codes to type. */
    public static final class ColorPick extends Widget {
        private static final int CELL = 13, STEP = 15;
        private final String label;
        private final java.util.function.Supplier<String> get;
        private final java.util.function.Consumer<String> set;
        private final boolean canBeNone;

        /** get and set use "#22C3E6", or "" for none. */
        public ColorPick(String label, java.util.function.Supplier<String> get, java.util.function.Consumer<String> set, boolean canBeNone) {
            super(34);
            this.label = label;
            this.get = get;
            this.set = set;
            this.canBeNone = canBeNone;
        }

        private int rgb() {
            try {
                return Integer.parseInt(get.get().replace("#", ""), 16) & 0xFFFFFF;
            } catch (NumberFormatException e) {
                return -1;
            }
        }

        private int perLine() { return Math.max(4, (w - 12) / STEP); }

        /** Swatches, then None when it's allowed. */
        private int cells() { return ColorNames.QUICK.length + (canBeNone ? 1 : 0); }

        @Override public void measure(Font f) { h = 21 + (cells() + perLine() - 1) / perLine() * STEP + 2; }

        private int cx(int i) { return x + 6 + i % perLine() * STEP; }

        private int cy(int i) { return y + 20 + i / perLine() * STEP; }

        private int at(Ctx c) {
            for (int i = 0; i < cells(); i++) if (Theme.inside(c.mx, c.my, cx(i), cy(i), CELL, CELL)) return i;
            return -1;
        }

        private static final int MORE_W = 40;

        private boolean overMore(Ctx c) { return Theme.inside(c.mx, c.my, x + w - MORE_W - 4, y + 3, MORE_W, 14); }

        @Override public void render(Ctx c) {
            int now = rgb();
            Theme.card(c.g, x, y, w, h, Theme.ROW, false);
            int lx = x + 6, room = w - MORE_W - 16;
            if (now >= 0) Theme.box(c.g, lx, y + 5, 10, 10, 0xFF000000 | now);
            String name = now < 0 ? canBeNone ? "None" : "Pick one" : ColorNames.of(now);
            int nw = Theme.width(c.font, name);
            String l = Theme.fit(c.font, label, room - 18 - nw - 6);
            Theme.text(c.g, c.font, l, lx + (now >= 0 ? 14 : 0), y + 6, Theme.TEXT);
            Theme.text(c.g, c.font, name, lx + (now >= 0 ? 14 : 0) + Theme.width(c.font, l) + 6, y + 6, Theme.LABEL);
            boolean mh = overMore(c);
            Theme.frame(c.g, x + w - MORE_W - 4, y + 3, MORE_W, 14, mh ? Theme.ROW_HOVER : Theme.CONTROL, mh ? Theme.BORDER_HOT : Theme.BORDER);
            Theme.centered(c.g, c.font, "More", x + w - MORE_W / 2 - 4, y + 6, Theme.TEXT);
            int over = at(c);
            for (int i = 0; i < cells(); i++) {
                boolean none = i >= ColorNames.QUICK.length, sel = none ? now < 0 : now == ColorNames.QUICK[i];
                Theme.box(c.g, cx(i) - 1, cy(i) - 1, CELL + 2, CELL + 2, sel ? 0xFFFFFFFF : over == i ? Theme.LABEL : 0x30FFFFFF);
                Theme.box(c.g, cx(i), cy(i), CELL, CELL, none ? 0xFF101722 : 0xFF000000 | ColorNames.QUICK[i]);
                if (none) Theme.centered(c.g, c.font, "\u00d7", cx(i) + CELL / 2 + 1, cy(i) + 3, Theme.LABEL);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            int i = at(c);
            if (overMore(c)) c.screen.openPopover(new Widgets.ColorPopover(() -> 0xFF000000 | Math.max(0, rgb()), v -> set.accept(Widgets.hex(v)), x + w - 4, c.screen.screenY(y + 19)));
            else if (i >= 0) set.accept(i < ColorNames.QUICK.length ? Widgets.hex(ColorNames.QUICK[i]) : "");
            else return false;
            clickSound();
            return true;
        }

        @Override public String tooltip(Ctx c) {
            int i = at(c);
            return i < 0 ? overMore(c) ? "Any other colour" : null : i < ColorNames.QUICK.length ? ColorNames.of(ColorNames.QUICK[i]) : "None";
        }
    }

    /** The cape being made, big. It's as tall as the options beside it and the cape stays in view while you scroll them. */
    public static final class CapePreview extends Widget {
        private static final int DOT = 2, CARD = 16 * Capes.S * DOT + 12;
        private final JsonObject item;
        private final java.util.List<Widgets.Button> buttons;
        private String drawn = "";
        private int[] px;

        /** The buttons go under the cape and move with it. */
        public CapePreview(JsonObject item, java.util.List<Widgets.Button> buttons) {
            super(CARD + buttons.size() * 24);
            this.item = item;
            this.buttons = buttons;
        }

        private int top(Ctx c) { return y + Math.max(0, Math.min(h - CARD - buttons.size() * 24, c.screen.pageTop() + 4 - y)); }

        private void place(Ctx c) {
            int at = top(c) + CARD + 6;
            for (Widgets.Button b : buttons) { b.x = x; b.y = at; b.w = w; b.h = 18; at += 24; }
        }

        @Override public boolean click(Ctx c, int b) {
            place(c);
            for (Widgets.Button x : buttons) if (x.over(c)) return x.click(c, b);
            return false;
        }

        @Override public void render(Ctx c) {
            String now = item.toString();
            if (px == null || !now.equals(drawn)) { px = Capes.back(item); drawn = now; }
            int top = top(c);
            place(c);
            for (Widgets.Button b : buttons) b.render(c);
            Theme.card(c.g, x, top, w, CARD, 0xFF2A3442, false);
            int cols = 10 * Capes.S, rows = 16 * Capes.S, x0 = x + (w - cols * DOT) / 2, y0 = top + 6;
            for (int r = 0; r < rows; r++) for (int i = 0; i < cols; ) {   // a run of one colour at a time
                int from = i, col = px[r * cols + i];
                while (i < cols && px[r * cols + i] == col) i++;
                c.g.fill(x0 + from * DOT, y0 + r * DOT, x0 + i * DOT, y0 + (r + 1) * DOT, col);
            }
        }
    }

    /** A theme or cape as a card: its look, its name, and a line; click to use it. */
    public static final class LookCard extends Widget {
        private final JsonObject item;
        private final boolean cape, on, owned;
        private final Runnable click;
        private final String tip;

        public LookCard(JsonObject item, boolean cape, boolean on, boolean owned, Runnable click) {
            this(item, cape, on, owned, null, click);
        }

        /** With what clicking does, for when you point at it ("" for nothing). */
        public LookCard(JsonObject item, boolean cape, boolean on, boolean owned, String tip, Runnable click) {
            super(cape ? 62 : 40);
            this.tip = tip;
            this.item = item;
            this.cape = cape;
            this.on = on;
            this.owned = owned;
            this.click = click;
        }

        @Override public void render(Ctx c) {
            Theme.card(c.g, x, y, w, h, on ? Theme.mix(Theme.accent(), 0xFF0F1620, 0.7f) : hoverColor(c, Theme.ROW, Theme.ROW_HOVER), on || hover > 0.5f);
            if (cape) c.g.blit(Capes.texture(item), x + (w - 25) / 2, y + 5, 25, 40, Capes.S, Capes.S, 10 * Capes.S, 16 * Capes.S, 64 * Capes.S, 32 * Capes.S, owned ? 0xFFFFFFFF : 0x80FFFFFF);
            else Theme.gradientBox(c.g, x + 6, y + 6, w - 12, 16, 0xFF000000 | Live.color(item, "a", 0x22C3E6), 0xFF000000 | Live.color(item, "b", 0x8B5CF6));
            String n = Theme.fit(c.font, Live.str(item, "name"), w - 8);
            Theme.text(c.g, c.font, n, x + (w - Theme.width(c.font, n)) / 2, y + h - 12, owned ? Theme.TEXT : Theme.DIM);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            clickSound();
            click.run();
            return true;
        }

        @Override public String tooltip(Ctx c) { return tip != null ? tip.isEmpty() ? null : tip : owned ? on ? "You're using this. Click to take it off" : "Click to use it" : "You don't have this one yet"; }
    }

    /** Bars for numbers over days, with the day and number when you point at one. */
    public static final class Bars extends Widget {
        private final String[] names;
        private final long[] values;

        public Bars(String[] names, long[] values) { super(64); this.names = names; this.values = values; }

        private int at(Ctx c) { return over(c) && values.length > 0 ? Math.min(values.length - 1, (c.mx - x) * values.length / Math.max(1, w)) : -1; }

        @Override public void render(Ctx c) {
            long max = 1;
            for (long v : values) max = Math.max(max, v);
            int hot = at(c);
            c.g.fill(x, y + h - 1, x + w, y + h, Theme.BORDER);
            for (int i = 0; i < values.length; i++) {
                int x1 = x + i * w / values.length, x2 = Math.max(x1 + 1, x + (i + 1) * w / values.length - 2), bh = Math.round((h - 14) * (float) values[i] / max);
                c.g.fill(x1, y + h - 1 - bh, x2, y + h - 1, i == hot ? Theme.TEXT : Theme.accent());
            }
            int show = hot >= 0 ? hot : values.length - 1;
            if (show >= 0) Theme.right(c.g, c.font, names[show] + ": " + values[show], x + w, y, Theme.LABEL);
        }
    }

    /** One bracket match: two names, the winner bright. */
    public static final class Match extends Widget {
        private final String a, b;
        private final int won;

        public Match(String a, String b, int won) { super(26); this.a = a; this.b = b; this.won = won; }

        @Override public void render(Ctx c) {
            Theme.card(c.g, x, y, w, h, Theme.ROW, false);
            Theme.text(c.g, c.font, Theme.fit(c.font, a, w - 12), x + 6, y + 4, won == 1 ? Theme.DIM : won == 0 ? Theme.GOOD : Theme.TEXT);
            Theme.text(c.g, c.font, Theme.fit(c.font, b, w - 12), x + 6, y + 14, won == 0 ? Theme.DIM : won == 1 ? Theme.GOOD : Theme.TEXT);
        }
    }
}
