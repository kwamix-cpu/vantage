package vantage.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.Identifier;
import vantage.badge.CapeArt;
import vantage.badge.Capes;
import vantage.compat.Gfx;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** What the cape designer is made of: pictures to pick from, and the cape itself to move things on and draw on (1.3.15-beta.10). */
public final class CapeWidgets {
    private CapeWidgets() {}

    /** Small pictures to pick from, as many beside each other as fit. The name shows when you point at one. */
    public static final class Pictures extends Widget {
        private final String[] names;
        private final Supplier<Identifier> pictures;
        private final int pw, ph, cw, ch;
        private final java.util.function.IntPredicate selected;
        private final IntConsumer pick;

        /** pictures: one texture with each picture (pw x ph dots) under the one before. cw, ch: how big each is shown. */
        public Pictures(String[] names, Supplier<Identifier> pictures, int pw, int ph, int cw, int ch, IntSupplier selected, IntConsumer pick) { this(names, pictures, pw, ph, cw, ch, i -> i == selected.getAsInt(), pick); }

        /** The same, where more than one can be on. */
        public Pictures(String[] names, Supplier<Identifier> pictures, int pw, int ph, int cw, int ch, java.util.function.IntPredicate selected, IntConsumer pick) {
            super(ch);
            this.names = names;
            this.pictures = pictures;
            this.pw = pw;
            this.ph = ph;
            this.cw = cw;
            this.ch = ch;
            this.selected = selected;
            this.pick = pick;
        }

        private static final int PAD = 4;

        private int perLine() { return Math.max(1, (w + PAD) / (cw + PAD * 3)); }

        private int stepX() { return (w + PAD) / perLine(); }

        private int stepY() { return ch + PAD * 3; }

        @Override public void measure(Font f) { h = (names.length + perLine() - 1) / perLine() * stepY() - PAD; }

        private int at(Ctx c) {
            if (!over(c)) return -1;
            int col = (c.mx - x) / stepX(), i = (c.my - y) / stepY() * perLine() + col;
            return col < perLine() && i < names.length ? i : -1;
        }

        @Override public void render(Ctx c) {
            Identifier tex = pictures.get();
            int over = at(c);
            for (int i = 0; i < names.length; i++) {
                int bx = x + i % perLine() * stepX(), by = y + i / perLine() * stepY(), bw = stepX() - PAD;
                boolean sel = selected.test(i);
                Theme.frame(c.g, bx, by, bw, ch + PAD * 2, sel ? Theme.alpha(Theme.accent(), 0x40) : i == over ? Theme.ROW_HOVER : Theme.ROW, sel ? Theme.accent() : i == over ? Theme.BORDER_HOT : 0);
                c.g.blit(tex, bx + (bw - cw) / 2, by + PAD, cw, ch, 0, i * ph, pw, ph, pw, ph * names.length, 0xFFFFFFFF);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            int i = at(c);
            if (b != 0 || i < 0) return false;
            clickSound();
            pick.accept(i);
            return true;
        }

        @Override public String tooltip(Ctx c) { int i = at(c); return i < 0 ? null : names[i]; }
    }

    private static String patternsIn;

    /** Every pattern in this cape's colours. */
    public static Identifier patterns(JsonObject cape) {
        String now = vantage.remote.Live.str(cape, "a") + vantage.remote.Live.str(cape, "b") + vantage.remote.Live.str(cape, "c");
        if (!now.equals(patternsIn)) { Gfx.texture("cape_patterns", PATTERN_W, PATTERN_H * CapeArt.STYLES.length, CapeArt.patterns(cape, PATTERN_W, PATTERN_H)); patternsIn = now; }
        return vantage.compat.Mc.id("cape_patterns");
    }

    public static final int PATTERN_W = 60, PATTERN_H = 96, SYMBOL = 64;
    private static Identifier symbols, effects;

    public static Identifier effects() {
        if (effects == null) effects = Gfx.texture("cape_effects", PATTERN_W, PATTERN_H * vantage.badge.CapeEffects.KINDS.size(), CapeArt.effects(PATTERN_W, PATTERN_H));
        return effects;
    }

    public static Identifier symbols() {
        if (symbols == null) symbols = Gfx.texture("cape_symbols", SYMBOL, SYMBOL * CapeArt.symbols().length, CapeArt.symbols(SYMBOL));
        return symbols;
    }

    /** Colours that go well together, as a card. Click to use them. */
    public static final class ColorSet extends Widget {
        private final String name;
        private final int[] colors;
        private final Runnable use;

        public ColorSet(String name, int[] colors, Runnable use) { super(34); this.name = name; this.colors = colors; this.use = use; }

        @Override public void render(Ctx c) {
            Theme.frame(c.g, x, y, w, h, hoverColor(c, Theme.ROW, Theme.ROW_HOVER), hover > 0.5f ? Theme.BORDER_HOT : 0);
            int from = x + 5, room = w - 10;
            for (int i = 0; i < colors.length; i++) c.g.fill(from + room * i / colors.length, y + 5, from + room * (i + 1) / colors.length, y + 18, 0xFF000000 | colors[i]);
            Theme.text(c.g, c.font, Theme.fit(c.font, name, room), from, y + 22, Theme.TEXT);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            clickSound();
            use.run();
            return true;
        }
    }

    /** The back of the cape, flat and big. */
    private abstract static class Flat extends Widget {
        final Supplier<JsonObject> cape;

        Flat(int h, Supplier<JsonObject> cape) { super(h); this.cape = cape; }

        int capeW() { return Math.min(w, h * 10 / 16); }

        int capeH() { return capeW() * 16 / 10; }

        int left() { return x + (w - capeW()) / 2; }

        void cape(Ctx c) {
            int s = Capes.S;
            c.g.blit(Capes.trying(cape.get()), left(), y, capeW(), capeH(), s, s, 10 * s, 16 * s, 64 * s, 32 * s, 0xFFFFFFFF);
        }

        /** Where the mouse is on the cape, 10 wide and 16 high. */
        float capeX(Ctx c) { return (c.mx + 0.5f - left()) * 10f / capeW(); }

        float capeY(Ctx c) { return (c.my + 0.5f - y) * 16f / capeH(); }

        boolean on(Ctx c) { return Theme.inside(c.mx, c.my, left(), y, capeW(), capeH()); }

        int screenX(float cx) { return left() + Math.round(cx * capeW() / 10); }

        int screenY(float cy) { return y + Math.round(cy * capeH() / 16); }
    }

    /** A cape to move something on: drag it, pull a corner to change its size, or use the mouse wheel and the arrow keys. */
    private abstract static class Movable extends Flat {
        private boolean moving, sizing, midX, midY;
        private float fromX, fromY, fromSize, fromFar;

        Movable(int h, Supplier<JsonObject> cape) { super(h, cape); }

        /** The thing's middle, width, height and turn; null when there's nothing to move. */
        abstract float[] box();

        /** What x, y and s are kept in. */
        abstract JsonObject kept();

        abstract int least();

        abstract int most();

        /** How far over the cape's sides its middle may go. */
        abstract float beyond();

        abstract int size();

        /** Picks what's at this place. False when there's nothing. */
        abstract boolean pick(float px, float py);

        private float[] corner(float[] b, int k) {
            double r = Math.toRadians(b[4]);
            float dx = (k % 2 == 0 ? -1 : 1) * (b[2] / 2 + 0.25f), dy = (k < 2 ? -1 : 1) * (b[3] / 2 + 0.25f);
            return new float[]{(float) (b[0] + dx * Math.cos(r) - dy * Math.sin(r)), (float) (b[1] + dx * Math.sin(r) + dy * Math.cos(r))};
        }

        private static boolean shown(float[] p) { return p[0] > -0.6f && p[0] < 10.6f && p[1] > -0.6f && p[1] < 16.6f; }

        @Override public void render(Ctx c) {
            cape(c);
            float[] b = box();
            if (b == null) return;
            if (moving && midX) c.g.fill(screenX(5), y, screenX(5) + 1, y + capeH(), 0xC0FFFFFF);
            if (moving && midY) c.g.fill(left(), screenY(8), left() + capeW(), screenY(8) + 1, 0xC0FFFFFF);
            for (int k = 0; k < 4; k++) {   // four corners around it, turned with it
                float[] p = corner(b, k);
                if (!shown(p)) continue;
                int px = screenX(p[0]), py = screenY(p[1]), big = Math.abs(c.mx - px) < 5 && Math.abs(c.my - py) < 5 ? 1 : 0;
                c.g.fill(px - 3 - big, py - 3 - big, px + 3 + big, py + 3 + big, 0xFF000000);
                c.g.fill(px - 2 - big, py - 2 - big, px + 2 + big, py + 2 + big, sizing || big > 0 ? Theme.accent() : 0xFFFFFFFF);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            moving = sizing = midX = midY = false;
            float px = capeX(c), py = capeY(c);
            float[] now = box();
            if (now != null) for (int k = 0; k < 4; k++) {
                float[] p = corner(now, k);
                if (shown(p) && Math.abs(c.mx - screenX(p[0])) < 5 && Math.abs(c.my - screenY(p[1])) < 5) {
                    sizing = true;
                    fromSize = size();
                    fromFar = Math.max(0.3f, (float) Math.hypot(px - now[0], py - now[1]));
                    return true;
                }
            }
            if (!on(c)) return false;
            if (!pick(px, py)) return true;
            now = box();
            if (now == null) return true;
            fromX = px - now[0];
            fromY = py - now[1];
            moving = true;
            return true;
        }

        @Override public void drag(Ctx c) {
            if (!moving && !sizing) return;
            float[] b = box();
            JsonObject l = b == null ? null : kept();
            if (l == null) return;
            if (sizing) resize(Math.round(fromSize * (float) Math.hypot(capeX(c) - b[0], capeY(c) - b[1]) / fromFar));
            if (!moving) return;
            float nx = capeX(c) - fromX, ny = capeY(c) - fromY;
            midX = Math.abs(nx - 5) < 0.3f;   // it holds on to the middle
            midY = Math.abs(ny - 8) < 0.3f;
            move(l, midX ? 5 : nx, midY ? 8 : ny);
        }

        private void resize(int s) { JsonObject l = kept(); if (l != null) l.addProperty("s", Math.max(least(), Math.min(most(), s))); }

        private void move(JsonObject l, float nx, float ny) {
            float far = beyond();
            l.addProperty("x", Math.round(Math.max(-far, Math.min(10 + far, nx)) * 10));
            l.addProperty("y", Math.round(Math.max(-far, Math.min(16 + far, ny)) * 10));
        }

        @Override public void release(Ctx c) { moving = sizing = false; }

        @Override public boolean wheel(Ctx c, double by) {
            if (!on(c) || box() == null) return false;
            int now = size();
            resize(by > 0 ? Math.max(now + 1, Math.round(now * 1.06f)) : Math.min(now - 1, Math.round(now / 1.06f)));
            return true;
        }

        @Override public boolean key(Ctx c, int key) {
            if (Widgets.TextBox.focused != null || key < 262 || key > 265) return false;   // right, left, down, up
            float[] b = box();
            JsonObject l = b == null ? null : kept();
            if (l == null) return false;
            move(l, b[0] + (key == 262 ? 0.1f : key == 263 ? -0.1f : 0), b[1] + (key == 264 ? 0.1f : key == 265 ? -0.1f : 0));
            return true;
        }
    }

    /** The cape with its symbols and words: click one to pick it. */
    public static final class Place extends Movable {
        private final IntSupplier selected;
        private final IntConsumer select;
        private final Supplier<JsonObject> kept;

        /** kept: where a change to the picked one goes, or null while it's locked. */
        public Place(int h, Supplier<JsonObject> cape, IntSupplier selected, IntConsumer select, Supplier<JsonObject> kept) { super(h, cape); this.selected = selected; this.select = select; this.kept = kept; }

        private static boolean locked(JsonObject c, int i) { return c.get("layers") instanceof JsonArray l && i < l.size() && l.get(i) instanceof JsonObject o && vantage.remote.Live.bool(o, "lock"); }

        private CapeArt.Sticker sticker() {
            List<CapeArt.Sticker> all = CapeArt.stickers(cape.get());
            int i = selected.getAsInt();
            return i < 0 || i >= all.size() || all.get(i).hidden() || locked(cape.get(), i) ? null : all.get(i).at(Capes.moment(cape.get()));
        }

        @Override float[] box() { CapeArt.Sticker s = sticker(); return s == null ? null : new float[]{s.x(), s.y(), s.width(), s.height(), s.turn()}; }

        @Override JsonObject kept() { return kept.get(); }

        @Override int least() { return 10; }

        @Override int most() { return 300; }

        @Override float beyond() { return 4; }

        @Override int size() { CapeArt.Sticker s = sticker(); return s == null ? 60 : Math.round(s.size() * 10); }

        @Override boolean pick(float px, float py) {
            JsonObject c = cape.get();
            float t = Capes.moment(c);
            List<CapeArt.Sticker> all = CapeArt.stickers(c);
            int now = selected.getAsInt(), hit = -1;
            for (int i = all.size(); i >= 0 && hit < 0; i--) {   // the picked one first, then from the front to the back
                int j = i == all.size() ? now : i;
                if (j >= 0 && j < all.size() && !all.get(j).hidden() && !locked(c, j) && all.get(j).at(t).over(px, py)) hit = j;
            }
            if (hit < 0) return false;
            if (hit != now) { clickSound(); select.accept(hit); }
            return true;
        }
    }

    /** The cape's symbols and words as a list, the front one on top: pick, hide, lock and move them (1.3.17-beta.11). */
    public static final class Layers extends Widget {
        private static final int ROW = 17;
        private final JsonArray all;
        private final IntSupplier selected;
        private final IntConsumer select;
        private final Runnable changed;

        public Layers(JsonArray all, IntSupplier selected, IntConsumer select, Runnable changed) { super(all.size() * ROW); this.all = all; this.selected = selected; this.select = select; this.changed = changed; }

        private int at(Ctx c) { return over(c) ? all.size() - 1 - Math.min(all.size() - 1, (c.my - y) / ROW) : -1; }

        /** 0 hide, 1 lock, 2 back, 3 forward, -1 its name. */
        private int part(Ctx c) { int dx = c.mx - x; return dx < 16 ? 0 : dx < 32 ? 1 : dx >= w - 16 ? 3 : dx >= w - 32 ? 2 : -1; }

        private boolean flag(int i, String k) { return vantage.remote.Live.bool(all.get(i).getAsJsonObject(), k); }

        public static String name(JsonObject o) { String v = vantage.remote.Live.str(o, "v").trim(); return v.isEmpty() ? "Text" : v; }

        @Override public void render(Ctx c) {
            int over = at(c), part = part(c);
            for (int n = 0; n < all.size(); n++) {
                int i = all.size() - 1 - n, ry = y + n * ROW;
                boolean sel = i == selected.getAsInt(), hide = flag(i, "hide"), lock = flag(i, "lock");
                Theme.frame(c.g, x, ry, w, ROW - 1, sel ? Theme.alpha(Theme.accent(), 0x40) : i == over ? Theme.ROW_HOVER : Theme.ROW, sel ? Theme.accent() : 0);
                Theme.icon(c.g, hide ? Theme.Icon.EYE_OFF : Theme.Icon.EYE, x + 5, ry + 4, i == over && part == 0 ? Theme.accentSoft() : hide ? Theme.DIM : Theme.LABEL);
                Theme.icon(c.g, Theme.Icon.SHIELD, x + 21, ry + 4, i == over && part == 1 ? Theme.accentSoft() : lock ? Theme.WARN : Theme.alpha(Theme.DIM, 0x60));
                JsonObject o = all.get(i).getAsJsonObject();
                Theme.box(c.g, x + 36, ry + 4, 8, 8, 0xFF000000 | vantage.remote.Live.color(o, "col", 0xFFFFFF));
                Theme.text(c.g, c.font, Theme.fit(c.font, name(o), w - 84), x + 48, ry + 4, hide ? Theme.DIM : Theme.TEXT);
                if (i > 0) Theme.icon(c.g, Theme.Icon.DOWN, x + w - 28, ry + 4, i == over && part == 2 ? Theme.accentSoft() : Theme.DIM);
                if (i < all.size() - 1) Theme.icon(c.g, Theme.Icon.UP, x + w - 13, ry + 4, i == over && part == 3 ? Theme.accentSoft() : Theme.DIM);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            int i = at(c), part = part(c);
            if (b != 0 || i < 0) return false;
            clickSound();
            if (part == 0 || part == 1) all.get(i).getAsJsonObject().addProperty(part == 0 ? "hide" : "lock", !flag(i, part == 0 ? "hide" : "lock"));
            else if (part > 1) {
                int to = part == 2 ? i - 1 : i + 1, sel = selected.getAsInt();
                if (to < 0 || to >= all.size()) return true;
                com.google.gson.JsonElement e = all.get(i);
                all.set(i, all.get(to));
                all.set(to, e);
                select.accept(sel == i ? to : sel == to ? i : sel);
            } else select.accept(i);
            changed.run();
            return true;
        }

        @Override public String tooltip(Ctx c) {
            int i = at(c);
            return i < 0 ? null : switch (part(c)) { case 0 -> flag(i, "hide") ? "Show it" : "Hide it"; case 1 -> flag(i, "lock") ? "Unlock it" : "Lock it, so it can't be moved by accident"; case 2 -> "Move back"; case 3 -> "Move in front"; default -> null; };
        }
    }

    /** One round of a moving cape from left to right, with a line for each symbol and text and a mark for each of its keys (1.3.17-beta.11). */
    public static final class Timeline extends Widget {
        private static final int TOP = 15, ROW = 15, NAMES = 74;
        private final Supplier<JsonObject> cape;
        private final IntSupplier selected;
        private final IntConsumer select;
        private JsonObject grabbed;
        private boolean moving;

        public Timeline(Supplier<JsonObject> cape, int rows, IntSupplier selected, IntConsumer select) { super(TOP + rows * ROW + 3); this.cape = cape; this.selected = selected; this.select = select; }

        private JsonArray layers() { return cape.get().get("layers") instanceof JsonArray l ? l : new JsonArray(); }

        private static JsonArray keys(com.google.gson.JsonElement layer) { return layer instanceof JsonObject o && o.get("keys") instanceof JsonArray k ? k : new JsonArray(); }

        private int from() { return x + NAMES; }

        private int wide() { return w - NAMES - 8; }

        private int px(float t) { return from() + Math.round(t * wide()); }

        private float time(Ctx c) { return Math.max(0, Math.min(0.99f, (c.mx - from()) / (float) wide())); }

        private int row(Ctx c) { int r = (c.my - y - TOP) / ROW; return c.my < y + TOP || r >= layers().size() ? -1 : layers().size() - 1 - r; }

        private JsonObject keyAt(Ctx c) {
            int i = row(c);
            if (i < 0) return null;
            for (var e : keys(layers().get(i))) if (Math.abs(px(vantage.remote.Live.num(e.getAsJsonObject(), "t") / 100f) - c.mx) <= 4) return e.getAsJsonObject();
            return null;
        }

        @Override public void render(Ctx c) {
            JsonArray all = layers();
            int ms = Math.max(5, (int) (cape.get().get("anim") instanceof JsonObject a && a.has("sec") ? vantage.remote.Live.num(a, "sec") : 40));
            Theme.frame(c.g, x, y, w, h, 0xE00E1724, Theme.BORDER);
            for (int i = 0; i <= 10; i++) {
                int at = px(i / 10f);
                c.g.fill(at, y + (i % 5 == 0 ? 9 : 11), at + 1, y + h - 2, i % 5 == 0 ? 0x30FFFFFF : 0x14FFFFFF);
                if (i % 5 == 0) Theme.smallCentered(c.g, c.font, String.format(java.util.Locale.ROOT, "%.1f s", ms * i / 100f), Math.min(at, x + w - 14), y + 2, Theme.DIM);
            }
            JsonObject hot = over(c) ? keyAt(c) : null;
            for (int n = 0; n < all.size(); n++) {
                int i = all.size() - 1 - n, ry = y + TOP + n * ROW;
                boolean sel = i == selected.getAsInt();
                if (sel) c.g.fill(x + 1, ry, x + w - 1, ry + ROW - 1, Theme.alpha(Theme.accent(), 0x28));
                Theme.text(c.g, c.font, Theme.fit(c.font, Layers.name(all.get(i).getAsJsonObject()), NAMES - 10), x + 5, ry + 3, sel ? Theme.TEXT : Theme.LABEL);
                JsonArray keys = keys(all.get(i));
                if (keys.size() > 1) c.g.fill(from(), ry + 6, from() + wide(), ry + 8, Theme.alpha(Theme.accent(), 0x60));
                for (var e : keys) {
                    JsonObject k = e.getAsJsonObject();
                    int kx = px(vantage.remote.Live.num(k, "t") / 100f), col = k == hot || k == grabbed ? 0xFFFFFFFF : sel ? Theme.accentSoft() : Theme.LABEL;
                    for (int d = 0; d < 4; d++) c.g.fill(kx - 3 + d, ry + 7 - d, kx + 4 - d, ry + 8 + d, col);   // a diamond
                }
            }
            int at = px(Capes.moment(cape.get()));
            c.g.fill(at, y + 1, at + 1, y + h - 1, Theme.WARN);
            c.g.fill(at - 2, y + 1, at + 3, y + 4, Theme.WARN);
        }

        @Override public boolean click(Ctx c, int b) {
            int i = row(c);
            JsonObject k = keyAt(c);
            moving = false;
            grabbed = null;
            if (b == 1 && k != null) {
                keys(layers().get(i)).remove(k);
                if (keys(layers().get(i)).isEmpty()) layers().get(i).getAsJsonObject().remove("keys");
                clickSound();
                c.screen.requestRebuild();
                return true;
            }
            if (b != 0) return false;
            if (i >= 0 && i != selected.getAsInt()) { clickSound(); select.accept(i); }
            if (c.mx < from() - 4) return true;
            grabbed = k;
            moving = true;
            Capes.held = k == null ? time(c) : vantage.remote.Live.num(k, "t") / 100f;
            return true;
        }

        @Override public void drag(Ctx c) {
            if (!moving) return;
            Capes.held = time(c);
            if (grabbed != null) grabbed.addProperty("t", Math.round(time(c) * 100));
        }

        @Override public void release(Ctx c) { if (moving) c.screen.requestRebuild(); moving = false; }

        @Override public String tooltip(Ctx c) { return !moving && keyAt(c) != null ? "Drag to change when. Right click to delete" : null; }
    }

    /** The colours a drawing has, to go on with one. */
    public static final class Used extends Widget {
        private final Supplier<JsonObject> cape;
        private final IntConsumer pick;

        public Used(Supplier<JsonObject> cape, IntConsumer pick) { super(16); this.cape = cape; this.pick = pick; }

        private int[] colours() {
            JsonObject c = cape.get();
            return java.util.Arrays.stream(vantage.remote.Live.str(c, CapeArt.fine(c) ? "hpal" : "pal").split(",")).filter(s -> s.matches("[0-9A-F]{6}")).mapToInt(s -> Integer.parseInt(s, 16)).limit(w / 13).toArray();
        }

        @Override public void render(Ctx c) {
            int[] all = colours();
            if (all.length == 0) Theme.text(c.g, c.font, "Nothing drawn yet", x + 2, y + 4, Theme.DIM);
            for (int i = 0; i < all.length; i++) {
                Theme.box(c.g, x + i * 13, y + 2, 12, 12, all[i] == Draw.color ? 0xFFFFFFFF : 0x40FFFFFF);
                Theme.box(c.g, x + i * 13 + 1, y + 3, 10, 10, 0xFF000000 | all[i]);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            int[] all = colours();
            int i = (c.mx - x) / 13;
            if (b != 0 || i < 0 || i >= all.length) return false;
            clickSound();
            pick.accept(all[i]);
            return true;
        }
    }

    /** The cape with your own picture on it. */
    public static final class PlacePicture extends Movable {
        public PlacePicture(int h, Supplier<JsonObject> cape) { super(h, cape); }

        @Override float[] box() {
            CapeArt.Photo p = CapeArt.photo(cape.get());
            return p == null || p.file() ? null : new float[]{p.x(), p.y(), p.width(), p.height(), p.turn()};
        }

        @Override JsonObject kept() { return cape.get().get("photo") instanceof JsonObject o && !vantage.remote.Live.bool(o, "file") ? o : null; }

        @Override int least() { return 5; }

        @Override int most() { return 600; }

        @Override float beyond() { return 25; }

        @Override int size() { return Math.round(CapeArt.photo(cape.get()).size() * 100); }

        @Override boolean pick(float px, float py) { return kept() != null; }
    }

    /** Where a picture can be dropped, or clicked to choose one. */
    public static final class Drop extends Widget {
        private final java.util.function.BooleanSupplier busy;
        private final Runnable choose;

        private final String files;

        /** files: which ones it takes, like "PNG or JPG". */
        public Drop(String files, java.util.function.BooleanSupplier busy, Runnable choose) { super(96); this.files = files; this.busy = busy; this.choose = choose; }

        @Override public void render(Ctx c) {
            Theme.frame(c.g, x, y, w, h, hoverColor(c, Theme.ROW, Theme.ROW_HOVER), hover > 0.5f ? Theme.accent() : Theme.BORDER_HOT);
            c.g.push();
            c.g.translate(x + w / 2f - 12, y + 18);
            c.g.scale(3, 3);
            Theme.icon(c.g, Theme.Icon.PLUS, 0, 0, Theme.accentSoft());
            c.g.pop();
            Theme.centered(c.g, c.font, busy.getAsBoolean() ? "Reading the picture..." : "Choose a picture", x + w / 2, y + 52, Theme.TEXT);
            Theme.smallCentered(c.g, c.font, "or drop a " + files + " on the game", x + w / 2, y + 68, Theme.DIM);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0 || busy.getAsBoolean()) return false;
            clickSound();
            choose.run();
            return true;
        }
    }

    /** What clicking the cape does while drawing. */
    public enum Tool { PAINT, FILL, ERASE, PICK, LINE, BOX, CIRCLE, LIGHTER, DARKER, SWAP, MOVE;

        boolean shape() { return this == LINE || this == BOX || this == CIRCLE; }

        /** The ones that only touch the square under the mouse. */
        boolean one() { return this == FILL || this == PICK || this == SWAP || this == MOVE; }
    }

    /** The cape with squares to colour in. Right click rubs out. */
    public static final class Draw extends Flat {
        /** What's picked now; kept while the page is built again. */
        public static Tool tool = Tool.PAINT;
        public static int brush = 1, color = 0xFFFFFF;
        public static boolean mirror;

        /** Whether boxes and circles are filled in. */
        public static boolean filled;

        /** How big it's shown (1, 2, 4 or 8), and which place of the cape is at the top left. */
        private static int zoom = 1;
        private static float viewX, viewY;

        public static int zoomed() { return zoom; }

        /** Shows it bigger or smaller, with this place of the cape staying where it is. */
        public static void zoom(int to, float cx, float cy) {
            float fx = (cx - viewX) * zoom / 10, fy = (cy - viewY) * zoom / 16;
            zoom = Math.max(1, Math.min(8, to));
            view(cx - fx * 10 / zoom, cy - fy * 16 / zoom);
        }

        private static void view(float x, float y) {
            viewX = Math.max(0, Math.min(10 - 10f / zoom, x));
            viewY = Math.max(0, Math.min(16 - 16f / zoom, y));
        }

        @Override float capeX(Ctx c) { return viewX + super.capeX(c) / zoom; }

        @Override float capeY(Ctx c) { return viewY + super.capeY(c) / zoom; }

        @Override int screenX(float cx) { return super.screenX((cx - viewX) * zoom); }

        @Override int screenY(float cy) { return super.screenY((cy - viewY) * zoom); }

        @Override public boolean wheel(Ctx c, double by) {
            if (!on(c)) return false;
            zoom(by > 0 ? zoom * 2 : zoom / 2, capeX(c), capeY(c));
            return true;
        }

        @Override public boolean key(Ctx c, int key) {
            if (zoom == 1 || Widgets.TextBox.focused != null || key < 262 || key > 265) return false;
            view(viewX + (key == 262 ? 1f : key == 263 ? -1f : 0) * 2 / zoom, viewY + (key == 264 ? 1f : key == 265 ? -1f : 0) * 2 / zoom);
            return true;
        }

        private int artW = CapeArt.ART_W, artH = CapeArt.ART_H;

        private void size() { artW = CapeArt.artW(cape.get()); artH = CapeArt.artH(cape.get()); }

        private int lastX, lastY, firstX, firstY;
        private boolean rubbing;
        private int[] before;   // the drawing without the shape that's being pulled

        public Draw(int h, Supplier<JsonObject> cape) { super(h, cape); }

        private int cell(float v, int most) { return Math.max(0, Math.min(most - 1, (int) Math.floor(v))); }

        private int cellX(Ctx c) { return cell(capeX(c) * artW / 10, artW); }

        private int cellY(Ctx c) { return cell(capeY(c) * artH / 16, artH); }

        @Override public void render(Ctx c) {
            size();
            int s = Capes.S;
            c.g.blit(Capes.trying(cape.get()), left(), y, capeW(), capeH(), s + viewX * s, s + viewY * s, 10 * s / zoom, 16 * s / zoom, 64 * s, 32 * s, 0xFFFFFFFF);
            int right = left() + capeW(), end = y + capeH();
            boolean faint = artW > CapeArt.ART_W && zoom == 1;   // small squares so close together hide the cape
            for (int i = 1; i < artW; i++) { int px = screenX(i * 10f / artW); if (px > left() && px < right && !(faint && i % 2 == 1)) c.g.fill(px, y, px + 1, end, i == artW / 2 ? 0x60FFFFFF : 0x1CFFFFFF); }
            for (int i = 1; i < artH; i++) { int py = screenY(i * 16f / artH); if (py > y && py < end && !(faint && i % 2 == 1)) c.g.fill(left(), py, right, py + 1, 0x1CFFFFFF); }
            if (!on(c)) return;
            int size = tool.one() ? 1 : brush, bx = cellX(c) - (size - 1) / 2, by = cellY(c) - (size - 1) / 2;
            int x1 = Math.max(left(), screenX(bx * 10f / artW)), y1 = Math.max(y, screenY(by * 16f / artH));
            int x2 = Math.min(left() + capeW() - 1, screenX((bx + size) * 10f / artW)), y2 = Math.min(y + capeH() - 1, screenY((by + size) * 16f / artH));
            c.g.outline(x1, y1, x2 - x1 + 1, y2 - y1 + 1, 0xFFFFFFFF);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b > 1 || !on(c)) return false;
            size();
            int[] px = CapeArt.art(cape.get());
            lastX = cellX(c);
            lastY = cellY(c);
            rubbing = b == 1 || tool == Tool.ERASE;
            int at = lastY * artW + lastX;
            if (b == 0 && tool == Tool.PICK) {
                if (px[at] != 0) { color = px[at] & 0xFFFFFF; tool = Tool.PAINT; clickSound(); c.screen.requestRebuild(); }
                return true;
            }
            if (b == 0 && tool == Tool.SWAP) {   // everything in this colour
                int was = px[at];
                for (int i = 0; i < px.length; i++) if (px[i] == was && was != 0) px[i] = 0xFF000000 | color;
                CapeArt.art(cape.get(), px);
                lastX = -1;
                return true;
            }
            if (b == 0 && tool == Tool.MOVE) {
                before = px.clone();
                firstX = lastX;
                firstY = lastY;
                return true;
            }
            if (b == 0 && tool == Tool.FILL) {
                fill(px, at, 0xFF000000 | color);
                if (mirror) fill(px, lastY * artW + artW - 1 - lastX, 0xFF000000 | color);
                CapeArt.art(cape.get(), px);
                lastX = -1;
                return true;
            }
            before = tool.shape() && b == 0 ? px.clone() : null;
            touched = new java.util.BitSet();
            firstX = lastX;
            firstY = lastY;
            dab(px, lastX, lastY);
            CapeArt.art(cape.get(), px);
            return true;
        }

        /** The line, box or circle from where the mouse went down to here. */
        private void shape(int[] px, int x2, int y2) {
            int x1 = firstX, y1 = firstY, l = Math.min(x1, x2), r = Math.max(x1, x2), t = Math.min(y1, y2), b = Math.max(y1, y2);
            if (tool == Tool.LINE) {
                int steps = Math.max(1, Math.max(r - l, b - t));
                for (int i = 0; i <= steps; i++) dab(px, x1 + Math.round((x2 - x1) * (float) i / steps), y1 + Math.round((y2 - y1) * (float) i / steps));
                return;
            }
            if (tool == Tool.BOX) {
                for (int yy = t; yy <= b; yy++) for (int xx = l; xx <= r; xx++) if (filled || xx == l || xx == r || yy == t || yy == b) dab(px, xx, yy);
                return;
            }
            float cx = (l + r) / 2f, cy = (t + b) / 2f, rx = (r - l + 1) / 2f, ry = (b - t + 1) / 2f;
            for (int yy = t; yy <= b; yy++) for (int xx = l; xx <= r; xx++)
                if (in(xx, yy, cx, cy, rx, ry) && (filled || !in(xx - 1, yy, cx, cy, rx, ry) || !in(xx + 1, yy, cx, cy, rx, ry) || !in(xx, yy - 1, cx, cy, rx, ry) || !in(xx, yy + 1, cx, cy, rx, ry))) dab(px, xx, yy);
        }

        private static boolean in(int x, int y, float cx, float cy, float rx, float ry) { float dx = (x - cx) / rx, dy = (y - cy) / ry; return dx * dx + dy * dy <= 1.02f; }

        @Override public void drag(Ctx c) {
            if (lastX < 0 || tool == Tool.PICK) return;
            int nx = cellX(c), ny = cellY(c);
            if (nx == lastX && ny == lastY) return;
            if (before != null) {
                int[] now = before.clone();
                lastX = nx;
                lastY = ny;
                if (tool == Tool.MOVE) {
                    for (int yy = 0; yy < artH; yy++) for (int xx = 0; xx < artW; xx++) {
                        int fx = xx - nx + firstX, fy = yy - ny + firstY;
                        now[yy * artW + xx] = fx < 0 || fy < 0 || fx >= artW || fy >= artH ? 0 : before[fy * artW + fx];
                    }
                } else shape(now, nx, ny);
                CapeArt.art(cape.get(), now);
                return;
            }
            int[] px = CapeArt.art(cape.get());
            int steps = Math.max(Math.abs(nx - lastX), Math.abs(ny - lastY));   // a fast mouse skips squares
            for (int i = 1; i <= steps; i++) dab(px, lastX + Math.round((nx - lastX) * (float) i / steps), lastY + Math.round((ny - lastY) * (float) i / steps));
            lastX = nx;
            lastY = ny;
            CapeArt.art(cape.get(), px);
        }

        /** The squares this stroke went over, so shading one twice doesn't make it darker and darker. */
        private java.util.BitSet touched = new java.util.BitSet();

        private void dab(int[] px, int cx, int cy) {
            for (int dy = 0; dy < brush; dy++) for (int dx = 0; dx < brush; dx++) {
                int ax = cx - (brush - 1) / 2 + dx, ay = cy - (brush - 1) / 2 + dy;
                if (ax < 0 || ay < 0 || ax >= artW || ay >= artH) continue;
                put(px, ay * artW + ax);
                if (mirror) put(px, ay * artW + artW - 1 - ax);
            }
        }

        private void put(int[] px, int i) {
            if (rubbing) px[i] = 0;
            else if (tool != Tool.LIGHTER && tool != Tool.DARKER) px[i] = 0xFF000000 | color;
            else if (px[i] != 0 && !touched.get(i)) { touched.set(i); px[i] = Theme.mix(px[i], tool == Tool.LIGHTER ? 0xFFFFFFFF : 0xFF000000, 0.15f); }
        }

        /** Colours every square that touches this one and looks the same. */
        private void fill(int[] px, int at, int to) {
            int was = px[at];
            if (was == to) return;
            java.util.ArrayDeque<Integer> todo = new java.util.ArrayDeque<>(List.of(at));
            while (!todo.isEmpty()) {
                int i = todo.pop();
                if (px[i] != was) continue;
                px[i] = to;
                int cx = i % artW;
                if (cx > 0) todo.push(i - 1);
                if (cx < artW - 1) todo.push(i + 1);
                if (i >= artW) todo.push(i - artW);
                if (i < px.length - artW) todo.push(i + artW);
            }
        }
    }
}
