package vantage.ui;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.Font;
import vantage.badge.Capes;
import vantage.compat.Gfx;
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

    /** What a page says when it has nothing to list: a picture, what's missing, and what to do about it. */
    public static final class Empty extends Widget {
        private final Theme.Icon icon;
        private final String title, what;

        public Empty(Theme.Icon icon, String title, String what) { super(120); this.icon = icon; this.title = title; this.what = what; }

        @Override public void render(Ctx c) {
            c.g.push();
            c.g.translate(x + w / 2f - 12, y + 26);
            c.g.scale(3, 3);
            Theme.icon(c.g, icon, 0, 0, Theme.DIM);
            c.g.pop();
            Theme.centered(c.g, c.font, title, x + w / 2, y + 66, Theme.TEXT);
            java.util.List<String> lines = Theme.wrap(c.font, what, Math.min(w - 20, 280));
            for (int i = 0; i < lines.size(); i++) Theme.centered(c.g, c.font, lines.get(i), x + w / 2, y + 82 + i * 11, Theme.LABEL);
        }
    }

    /** You in 3D, wearing a cape (null for what you have on in the game). Drag to turn. */
    public static final class Player extends Widget {
        private static float turn = 200;
        private final java.util.function.Supplier<JsonObject> cape;
        private int grabbed;
        private float from;
        private boolean broken;
        private java.util.function.BooleanSupplier wings = () -> false;

        /** Shows the cape as an elytra while this says so. */
        public Player wings(java.util.function.BooleanSupplier on) { wings = on; return this; }

        public Player(int h, java.util.function.Supplier<JsonObject> cape) { super(h); this.cape = cape; }

        /** Turns you to show the cape, or your face. */
        public static void face(boolean back) { turn = back ? 200 : 25; }

        @Override public void render(Ctx c) {
            Theme.gradientBox(c.g, x, y, w, h, Theme.alpha(Theme.accent(), 0x30), Theme.alpha(Theme.accent2(), 0x14));
            JsonObject on = cape.get();
            if (!broken) try {
                var skin = You.skin();
                c.g.player(on == null ? skin : Capes.tryOn(skin, on), turn, wings.getAsBoolean(), x, y + 6, w, h - 16);
            } catch (RuntimeException | LinkageError e) {
                vantage.Vantage.LOG.warn("Couldn't draw you in 3D", e);
                broken = true;
            }
            Theme.smallCentered(c.g, c.font, broken ? "No 3D view here" : "Drag to turn", x + w / 2, y + h - 10, Theme.DIM);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            grabbed = c.mx;
            from = turn;
            return true;
        }

        @Override public void drag(Ctx c) { turn = from - (c.mx - grabbed) * 1.6f; }
    }

    /** How a theme looks on the menu: a small window in its two colours, moving like the real one. */
    static void theme(Gfx g, JsonObject t, int x, int y, int w, int h) {
        int a = 0xFF000000 | Live.color(t, "a", 0x22C3E6), b = 0xFF000000 | Live.color(t, "b", 0x8B5CF6);
        long period = Math.max(500, Math.min(60_000, (Live.num(t, "speed") <= 0 ? 4 : Live.num(t, "speed")) * 1000));
        int now = Theme.mix(a, b, (float) (0.5 - 0.5 * Math.cos(System.currentTimeMillis() % period * 2 * Math.PI / period)));
        Theme.box(g, x, y, w, h, t.has("bg") ? 0xFF000000 | Live.color(t, "bg", 0x0F1620) : 0xFF0F1620);
        int side = Math.max(14, w / 4), bar = Math.max(6, h / 6);
        g.fill(x + side, y + 2, x + side + 1, y + h - 2, 0x18FFFFFF);
        Theme.box(g, x + 4, y + 4, side - 8, 3, 0x50FFFFFF);
        Theme.gradientBox(g, x + 4, y + h - bar - 2, side - 8, bar - 2, now, Theme.mix(now, b, 0.5f));
        int cols = 3, gap = 3, cw = (w - side - 5 - gap * cols) / cols, top = y + 4 + bar, ch = Math.max(5, (h - bar - 10) / 3 - gap);
        Theme.box(g, x + side + 5, y + 4, cw, Math.max(3, bar - 3), now);
        for (int i = 0; i < cols * 3; i++) {
            boolean on = i % 4 == 0 || i == 5;
            int bx = x + side + 5 + i % cols * (cw + gap), by = top + i / cols * (ch + gap);
            if (by + ch > y + h - 2) break;
            Theme.box(g, bx, by, cw, ch, on ? Theme.alpha(now, 0x70) : 0x18FFFFFF);
        }
    }

    /** A picture of a theme, big, for the one being made. */
    public static final class ThemeView extends Widget {
        private final JsonObject item;

        public ThemeView(JsonObject item) { super(104); this.item = item; }

        @Override public void render(Ctx c) { theme(c.g, item, x, y, w, h); }
    }

    /** What falls behind the menu with a seasonal look, in a box. */
    public static final class LookView extends Widget {
        private final JsonObject item;

        public LookView(JsonObject item) { super(150); this.item = item; }

        @Override public void render(Ctx c) {
            Theme.box(c.g, x, y, w, h, 0xFF0F1620);
            Seasonal.box(c.g, item, x, y, w, h, 34);
        }
    }

    /** A cosmetic as a card: how it looks, its name, and whether you have it on. Click to use it. */
    public static final class LookCard extends Widget {
        private final JsonObject item;
        private final String kind;
        private final boolean on, owned;
        private final Runnable click;
        private final String tip;

        /** kind: "capes", "themes", "looks" or "sounds". tip: what clicking does, null to say it by itself, "" for nothing. */
        public LookCard(JsonObject item, String kind, boolean on, boolean owned, String tip, Runnable click) {
            super(kind.equals("capes") ? 88 : 66);
            this.tip = tip;
            this.item = item;
            this.kind = kind;
            this.on = on;
            this.owned = owned;
            this.click = click;
        }

        @Override public String words() { return Live.str(item, "name"); }

        @Override public void render(Ctx c) {
            int fill = hoverColor(c, Theme.ROW, Theme.ROW_HOVER), px = x + 5, py = y + 5, pw = w - 10, ph = h - 25;
            Theme.frame(c.g, x, y, w, h, on ? Theme.alpha(Theme.accent(), 0x30) : fill, on ? Theme.accent() : hover > 0.5f ? Theme.BORDER_HOT : 0);
            switch (kind) {
                case "capes" -> {
                    Theme.box(c.g, px, py, pw, ph, 0x30000000);
                    int ch = ph - 6, cw = ch * 10 / 16;
                    var tex = Capes.texture(item);
                    if (tex != null) c.g.blit(tex, x + (w - cw) / 2, py + 3, cw, ch, Capes.S, Capes.S, 10 * Capes.S, 16 * Capes.S, 64 * Capes.S, 32 * Capes.S, owned ? 0xFFFFFFFF : 0x80FFFFFF);
                }
                case "themes" -> theme(c.g, item, px, py, pw, ph);
                case "looks" -> { Theme.box(c.g, px, py, pw, ph, 0xFF0F1620); Seasonal.box(c.g, item, px, py, pw, ph, 14); }
                default -> {
                    Theme.gradientBox(c.g, px, py, pw, ph, Theme.alpha(Live.color(item, "a", Theme.accent()), 0x38), Theme.alpha(Live.color(item, "b", Theme.accent2()), 0x18));
                    c.g.push();
                    c.g.translate(x + w / 2f - 8, py + ph / 2f - 8);
                    c.g.scale(2, 2);
                    Theme.icon(c.g, Theme.Icon.NOTE, 0, 0, 0xFF000000 | Live.color(item, "a", 0xE8EEF6));
                    c.g.pop();
                }
            }
            if (!owned) Theme.box(c.g, px, py, pw, ph, 0x90000000);
            if (Live.bool(item, "hid")) {
                String t = Theme.fit(c.font, "Unreleased", pw - 4);
                Theme.box(c.g, px, py + ph - 13, pw, 13, 0xD0101820);
                Theme.text(c.g, c.font, t, px + (pw - c.font.width(t)) / 2, py + ph - 10, 0xFFFFC857);
            }
            int ty = y + h - 14, end = x + w - 7;
            if (on) { Theme.icon(c.g, Theme.Icon.CHECK, end - 9, ty, Theme.accentSoft()); end -= 13; }
            else if (!owned) { Theme.icon(c.g, Theme.Icon.SHIELD, end - 9, ty, Theme.DIM); end -= 13; }
            Theme.text(c.g, c.font, Theme.fit(c.font, Live.str(item, "name"), end - x - 7), x + 7, ty, on ? 0xFFFFFFFF : owned ? Theme.TEXT : Theme.DIM);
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
