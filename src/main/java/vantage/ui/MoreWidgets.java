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

    /** What's in the open section: a button for each, going on to another line when they don't fit. With pictures while one line is enough. */
    public static final class Picks extends Widget {
        private static final int H = 18, STEP = 22, GAP = 4;
        private final java.util.List<String> names;
        private final java.util.List<Theme.Icon> icons;
        private final java.util.function.IntSupplier on;
        private final java.util.function.IntConsumer pick;
        private int[] px = new int[0], pw = new int[0], line = new int[0];
        private boolean pictures;

        public Picks(java.util.List<String> names, java.util.function.IntSupplier on, java.util.function.IntConsumer pick) { this(names, null, on, pick); }

        public Picks(java.util.List<String> names, java.util.List<Theme.Icon> icons, java.util.function.IntSupplier on, java.util.function.IntConsumer pick) {
            super(H);
            this.names = names;
            this.icons = icons;
            this.on = on;
            this.pick = pick;
        }

        @Override public void measure(Font f) {
            pictures = icons != null;
            lay(f);
            if (pictures && lines() > 1) { pictures = false; lay(f); }
            h = (lines() - 1) * STEP + H + 2;
        }

        private int lines() { return line.length == 0 ? 1 : line[line.length - 1] + 1; }

        private void lay(Font f) {
            pw = names.stream().mapToInt(n -> Theme.width(f, n) + 14 + (pictures ? 13 : 0)).toArray();
            line = MenuScreen.lines(pw, GAP, w);
            px = new int[pw.length];
            for (int i = 1; i < px.length; i++) px[i] = line[i] == line[i - 1] ? px[i - 1] + pw[i - 1] + GAP : 0;
        }

        private int at(Ctx c) {
            for (int i = 0; i < px.length; i++) if (Theme.inside(c.mx, c.my, x + px[i], y + line[i] * STEP, pw[i], H)) return i;
            return -1;
        }

        @Override public void render(Ctx c) {
            int hot = at(c), sel = on.getAsInt();
            for (int i = 0; i < px.length; i++) {
                int bx = x + px[i], by = y + line[i] * STEP;
                Widgets.chip(c.g, bx, by, pw[i], H, i == sel, i == hot);
                int col = i == sel ? 0xFFFFFFFF : i == hot ? Theme.TEXT : Theme.LABEL;
                if (pictures) Theme.icon(c.g, icons.get(i), bx + 7, by + 5, i == sel ? Theme.accent() : col);
                Theme.text(c.g, c.font, names.get(i), bx + 7 + (pictures ? 13 : 0), by + 5, col);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            int i = at(c);
            if (b != 0 || i < 0) return false;
            clickSound();
            pick.accept(i);
            return true;
        }
    }

    /**
     * A page's sections (2.0.0): always one line, at the top of the page. Each has its picture while there's room, then
     * only the names; the ones that still don't fit are in a list behind "More".
     */
    static final class Tabs extends Widget {
        static final int H = 21;
        private final java.util.List<Page.Section> all;
        private final java.util.function.Consumer<Page.Section> go;
        private int[] px = new int[0], pw = new int[0];
        private boolean pictures;
        private int pad, moreX, moreW;
        /** Where the line under the open one is; it slides to the next one you open. */
        private static float lineX = -1, lineW;
        private static String lineOf = "";
        private static long lineAt;

        Tabs(java.util.List<Page.Section> all, java.util.function.Consumer<Page.Section> go) {
            super(H);
            this.all = all;
            this.go = go;
        }

        private static String name(Page.Section s) { return Face.smooth() ? MenuEdits.t(s.name()) : s.name(); }

        private int width(Font f, int i) { return Theme.width(f, name(all.get(i))) + 2 * pad + (pictures ? 12 : 0); }

        private int total(Font f, boolean pictures, int pad) {
            this.pictures = pictures;
            this.pad = pad;
            int t = 0;
            for (int i = 0; i < all.size(); i++) t += width(f, i) + 2;
            return t - 2;
        }

        /** The least room that shows them all, with their names close together. */
        int least(Font f) { return total(f, false, 4); }

        int open() {
            for (int i = 0; i < all.size(); i++) if (all.get(i).on()) return i;
            return 0;
        }

        @Override public void measure(Font f) {
            int n = all.size();
            px = new int[n];
            pw = new int[n];
            moreW = 0;
            boolean fits = total(f, true, 8) <= w || total(f, true, 6) <= w || total(f, false, 8) <= w || total(f, false, 6) <= w || total(f, false, 4) <= w;
            boolean[] shown = new boolean[n];
            java.util.Arrays.fill(shown, true);
            if (!fits) {
                moreW = Theme.width(f, "More") + 20;
                int[] widths = new int[n];
                for (int i = 0; i < n; i++) widths[i] = width(f, i);
                shown = kept(widths, 2, w - moreW - 2, open());
            }
            int at = 0;
            for (int i = 0; i < n; i++) {
                if (!shown[i]) continue;
                px[i] = at;
                pw[i] = width(f, i);
                at += pw[i] + 2;
            }
            moreX = at;
        }

        /** Which tabs to show when they don't all fit: the first ones, and always the open one. */
        static boolean[] kept(int[] widths, int gap, int room, int open) {
            boolean[] out = new boolean[widths.length];
            int left = room - (widths.length == 0 ? 0 : widths[open] + gap);
            for (int i = 0; i < widths.length; i++) {
                if (i == open) { out[i] = true; continue; }
                if (left < widths[i] + gap) { left = 0; continue; }
                out[i] = true;
                left -= widths[i] + gap;
            }
            return out;
        }

        private int at(Ctx c) {
            for (int i = 0; i < px.length; i++) if (pw[i] > 0 && Theme.inside(c.mx, c.my, x + px[i], y, pw[i], h)) return i;
            return -1;
        }

        private boolean overMore(Ctx c) { return moreW > 0 && Theme.inside(c.mx, c.my, x + moreX, y, moreW, h); }

        @Override public void render(Ctx c) {
            int hot = at(c), sel = open();
            for (int i = 0; i < px.length; i++) {
                if (pw[i] == 0) continue;
                Page.Section s = all.get(i);
                int bx = x + px[i];
                boolean hidden = MenuEdits.hidden(s.key());   // only while the owner edits the menu
                if (i == sel) Theme.box(c.g, bx, y, pw[i], h - 3, Theme.alpha(Theme.accent(), 0x1E));
                else if (i == hot) Theme.box(c.g, bx, y, pw[i], h - 3, 0x10FFFFFF);
                int col = hidden ? Theme.DIM : i == sel ? 0xFFFFFFFF : i == hot ? Theme.TEXT : Theme.LABEL, tx = bx + pad;
                if (pictures) {
                    Theme.icon(c.g, s.icon(), tx, y + 5, i == sel ? Theme.accent() : i == hot ? Theme.TEXT : Theme.DIM);
                    tx += 12;
                }
                MenuEdits.key(s.key());
                Theme.text(c.g, c.font, s.name(), tx, y + 5, col);
                MenuEdits.key(null);
            }
            if (moreW > 0) {
                boolean over = overMore(c);
                if (over) Theme.box(c.g, x + moreX, y, moreW, h - 3, 0x10FFFFFF);
                Theme.text(c.g, c.font, "More", x + moreX + 5, y + 5, over ? Theme.TEXT : Theme.LABEL);
                Theme.icon(c.g, Theme.Icon.DOWN, x + moreX + moreW - 11, y + 5, over ? Theme.TEXT : Theme.DIM);
            }
            if (sel >= px.length) return;
            String of = all.get(0).name() + x;
            boolean jump = !of.equals(lineOf) || lineX < 0 || !vantage.config.Prefs.Appearance.ANIMATIONS.on();
            long now = System.nanoTime();   // own clock: the head row is drawn without a time step
            float k = jump ? 1 : Math.min(1, (now - lineAt) / 1e9f * 16);
            lineAt = now;
            lineOf = of;
            lineX += (px[sel] - lineX) * k;
            lineW += (pw[sel] - lineW) * k;
            Theme.pill(c.g, x + Math.round(lineX), y + h - 2, Math.round(lineW), 2, Theme.accent());
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            if (overMore(c)) {
                clickSound();
                java.util.List<Page.Section> rest = new java.util.ArrayList<>();
                for (int i = 0; i < pw.length; i++) if (pw[i] == 0) rest.add(all.get(i));
                c.screen.openPopover(new More(rest, go, x + moreX, y + h + 2, c.font));
                return true;
            }
            int i = at(c);
            if (i < 0) return false;
            clickSound();
            go.accept(all.get(i));
            return true;
        }
    }

    /** The tabs that didn't fit, as a list. */
    private static final class More extends Widget {
        private static final int ROW = 18;
        private final java.util.List<Page.Section> all;
        private final java.util.function.Consumer<Page.Section> go;

        More(java.util.List<Page.Section> all, java.util.function.Consumer<Page.Section> go, int x, int y, Font f) {
            super(all.size() * ROW + 6);
            this.all = all;
            this.go = go;
            this.x = x;
            this.y = y;
            for (Page.Section s : all) w = Math.max(w, Theme.width(f, s.name()) + 36);
        }

        private int at(Ctx c) { return Theme.inside(c.mx, c.my, x + 3, y + 3, w - 6, all.size() * ROW) ? (c.my - y - 3) / ROW : -1; }

        @Override public void render(Ctx c) {
            Theme.frame(c.g, x, y, w, h, Theme.POPUP, Theme.BORDER_HOT);
            int hot = at(c);
            for (int i = 0; i < all.size(); i++) {
                int by = y + 3 + i * ROW;
                if (i == hot) Theme.box(c.g, x + 3, by, w - 6, ROW, Theme.ROW_HOVER);
                Theme.icon(c.g, all.get(i).icon(), x + 10, by + 5, i == hot ? Theme.accent() : Theme.DIM);
                Theme.text(c.g, c.font, all.get(i).name(), x + 24, by + 5, i == hot ? 0xFFFFFFFF : Theme.LABEL);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            int i = at(c);
            if (b != 0 || i < 0) return true;
            clickSound();
            c.screen.closePopover();
            go.accept(all.get(i));
            return true;
        }
    }

    /** One chat message: who and when, and what they said under it. */
    public static final class Said extends Widget {
        private final String who, text;
        private final int color;
        private final long at;

        public Said(com.google.gson.JsonObject o) {
            super(20);
            who = vantage.remote.Live.str(o, "n");
            text = vantage.remote.Live.str(o, "text");
            at = vantage.remote.Live.num(o, "at");
            int c = Theme.TEXT;
            for (var r : vantage.badge.Roles.Role.values()) if (r.key.equals(vantage.remote.Live.str(o, "role"))) c = Theme.lighten(0xFF000000 | vantage.badge.Roles.color(r));
            color = c;
        }

        @Override public void measure(Font f) { h = 12 + Math.max(1, Theme.wrap(f, text, w - 4).size()) * 10; }

        @Override public void render(Ctx c) {
            Theme.text(c.g, c.font, who, x + 2, y + 1, color);
            if (at > 0) Theme.text(c.g, c.font, java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT)
                    .format(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault())), x + 2 + Theme.width(c.font, who) + 6, y + 1, Theme.DIM);
            var lines = Theme.wrap(c.font, text, w - 4);
            for (int i = 0; i < lines.size(); i++) Theme.text(c.g, c.font, lines.get(i), x + 2, y + 11 + i * 10, Theme.LABEL);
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
        private java.util.function.Supplier<vantage.badge.Wings.Worn> back = () -> null;

        /** The Vantage wings you have on. */
        public Player back(java.util.function.Supplier<vantage.badge.Wings.Worn> on) { back = on; return this; }

        /** Shows the cape as an elytra while this says so. */
        public Player wings(java.util.function.BooleanSupplier on) { wings = on; return this; }

        private java.util.function.Supplier<net.minecraft.world.entity.player.PlayerSkin> skin = You::skin;

        /** Another skin than yours. */
        public Player skin(java.util.function.Supplier<net.minecraft.world.entity.player.PlayerSkin> of) { skin = of; return this; }

        public Player(int h, java.util.function.Supplier<JsonObject> cape) { super(h); this.cape = cape; }

        /** Turns you to show the cape, or your face. */
        public static void face(boolean back) { turn = back ? 200 : 25; }

        @Override public void render(Ctx c) {
            Theme.gradientBox(c.g, x, y, w, h, Theme.alpha(Theme.accent(), 0x30), Theme.alpha(Theme.accent2(), 0x14));
            JsonObject on = cape.get();
            if (!broken) try {
                var skin = this.skin.get();
                c.g.player(on == null ? skin : Capes.tryOn(skin, on), turn, wings.getAsBoolean(), back.get(), x, y + 6, w, h - 16);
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

    /** A role that's being made, the way it shows over a head, in the tab list and in the Mod Mode line (1.3.17-beta.11). */
    public static final class RoleView extends Widget {
        private final java.util.function.Supplier<JsonObject> item;

        public RoleView(java.util.function.Supplier<JsonObject> item) { super(74); this.item = item; }

        public static vantage.badge.RoleLook look(JsonObject o) {
            JsonObject l = o.get("look") instanceof JsonObject x ? x : null;
            return vantage.badge.RoleLook.of(base(o) != null && (l == null || !Live.bool(l, "word")) ? "" : Live.str(o, "name"), Live.color(o, "color", 0xFFFFFF), l);
        }

        /** The role of Vantage's own that it changes, or null. */
        public static vantage.badge.Roles.Role base(JsonObject o) {
            for (var r : vantage.badge.Roles.Role.values()) if (r.key.equals(Live.str(o, "base"))) return r;
            return null;
        }

        /** A nametag in the middle of a box, as big as fits up to this. */
        static void tag(Ctx c, net.minecraft.network.chat.Component t, int x, int y, int w, int h, float most) {
            int tw = c.font.width(t);
            float k = Math.min(most, (w - 6) / (float) Math.max(1, tw + 4));
            c.g.push();
            c.g.translate(x + w / 2f, y + h / 2f);
            c.g.scale(k, k);
            c.g.fill(-tw / 2 - 2, -6, tw / 2 + 2, 5, 0x50000000);
            c.g.text(c.font, t, -tw / 2, -4, 0xFFFFFFFF, true);
            c.g.pop();
        }

        @Override public void render(Ctx c) {
            JsonObject o = item.get();
            String me = net.minecraft.client.Minecraft.getInstance().getUser().getName();
            var shown = vantage.badge.Roles.example(look(o), base(o), me, null);
            String[] where = {"Over their head", "In the tab list"};
            for (int i = 0; i < 2; i++) {
                int top = y + i * 37;
                Theme.small(c.g, c.font, where[i], x + 2, top, Theme.DIM);
                Theme.box(c.g, x, top + 9, w, 24, 0xFF5B7A9A);
                if (i == 0) tag(c, shown, x, top + 9, w, 24, 1.6f);
                else {
                    c.g.fill(x + 6, top + 15, x + w - 6, top + 27, 0x60000000);
                    int tw = c.font.width(shown);
                    float k = Math.min(1, (w - 18) / (float) Math.max(1, tw));
                    c.g.push();
                    c.g.translate(x + 9, top + 17);
                    c.g.scale(k, k);
                    c.g.text(c.font, shown, 0, 0, 0xFFFFFFFF, true);
                    c.g.pop();
                }
            }
        }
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

        /** kind: "capes", "wings", "themes", "looks" or "sounds". tip: what clicking does, null to say it by itself, "" for nothing. */
        public LookCard(JsonObject item, String kind, boolean on, boolean owned, String tip, Runnable click) {
            super(kind.equals("wings") ? item.has("id") ? 88 : 77 : !kind.equals("capes") ? 66 : item.has("id") ? 99 : 88);   // a made cape has a line for who made it
            this.tip = tip;
            this.item = item;
            this.kind = kind;
            this.on = on;
            this.owned = owned;
            this.click = click;
        }

        @Override public String words() { return Live.str(item, "name"); }

        @Override public void render(Ctx c) {
            int fill = hoverColor(c, Theme.ROW, Theme.ROW_HOVER), px = x + 5, py = y + 5, pw = w - 10, foot = (kind.equals("capes") || kind.equals("wings")) && item.has("id") ? 11 : 0, ph = h - 25 - foot;
            Theme.frame(c.g, x, y, w, h, on ? Theme.alpha(Theme.accent(), 0x30) : fill, on ? Theme.accent() : hover > 0.5f ? Theme.BORDER_HOT : 0);
            switch (kind) {
                case "capes" -> {
                    Theme.box(c.g, px, py, pw, ph, 0x30000000);
                    int ch = ph - 6, cw = ch * 10 / 16;
                    var tex = Capes.texture(item);
                    if (tex != null) c.g.blit(tex, x + (w - cw) / 2, py + 3, cw, ch, Capes.S, Capes.S, 10 * Capes.S, 16 * Capes.S, 64 * Capes.S, 32 * Capes.S, owned ? 0xFFFFFFFF : 0x80FFFFFF);
                }
                case "wings" -> {
                    Theme.box(c.g, px, py, pw, ph, 0x30000000);
                    var worn = vantage.badge.Wings.of(item);
                    int one = Math.min(pw / 2 - 3, (ph - 4) * vantage.badge.Wings.WIDE / vantage.badge.Wings.HIGH), high = one * vantage.badge.Wings.HIGH / vantage.badge.Wings.WIDE, top = py + (ph - high) / 2;
                    if (worn != null) worn.draw(c.g, x + w / 2, top, one, high);
                }
                case "themes" -> theme(c.g, item, px, py, pw, ph);
                case "looks" -> { Theme.box(c.g, px, py, pw, ph, 0xFF0F1620); Seasonal.box(c.g, item, px, py, pw, ph, 14); }
                case "roles" -> {
                    Theme.box(c.g, px, py, pw, ph, 0x40000000);
                    RoleView.tag(c, vantage.badge.Roles.example(RoleView.look(item), RoleView.base(item), "Steve", null), px, py, pw, ph, 1.5f);
                }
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
            int ty = y + h - 14 - foot, end = x + w - 7;
            String maker = foot == 0 ? "" : Live.str(item, "maker");
            if (!maker.isEmpty()) Theme.text(c.g, c.font, Theme.fit(c.font, "by " + maker, w - 14), x + 7, ty + 11, Theme.DIM);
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
