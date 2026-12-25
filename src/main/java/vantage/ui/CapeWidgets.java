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
        private final IntSupplier selected;
        private final IntConsumer pick;

        /** pictures: one texture with each picture (pw x ph dots) under the one before. cw, ch: how big each is shown. */
        public Pictures(String[] names, Supplier<Identifier> pictures, int pw, int ph, int cw, int ch, IntSupplier selected, IntConsumer pick) {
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
            int over = at(c), sel = selected.getAsInt();
            for (int i = 0; i < names.length; i++) {
                int bx = x + i % perLine() * stepX(), by = y + i / perLine() * stepY(), bw = stepX() - PAD;
                Theme.frame(c.g, bx, by, bw, ch + PAD * 2, i == sel ? Theme.alpha(Theme.accent(), 0x40) : i == over ? Theme.ROW_HOVER : Theme.ROW, i == sel ? Theme.accent() : i == over ? Theme.BORDER_HOT : 0);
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
    private static Identifier symbols;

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

    /** The cape with its symbols and words: click one to pick it, drag it to move it, arrow keys for a small step. */
    public static final class Place extends Flat {
        private final IntSupplier selected;
        private final IntConsumer select;
        private boolean moving, midX, midY;
        private float fromX, fromY;

        public Place(int h, Supplier<JsonObject> cape, IntSupplier selected, IntConsumer select) { super(h, cape); this.selected = selected; this.select = select; }

        private JsonObject layer() {
            int i = selected.getAsInt();
            return cape.get().get("layers") instanceof JsonArray l && i >= 0 && i < l.size() ? l.get(i).getAsJsonObject() : null;
        }

        @Override public void render(Ctx c) {
            cape(c);
            List<CapeArt.Sticker> all = CapeArt.stickers(cape.get());
            int i = selected.getAsInt();
            if (i < 0 || i >= all.size()) return;
            if (moving && midX) c.g.fill(screenX(5), y, screenX(5) + 1, y + capeH(), 0xC0FFFFFF);
            if (moving && midY) c.g.fill(left(), screenY(8), left() + capeW(), screenY(8) + 1, 0xC0FFFFFF);
            // four corners around the picked one, turned with it
            CapeArt.Sticker s = all.get(i);
            double r = Math.toRadians(s.turn());
            float hw = s.width() / 2 + 0.25f, hh = s.height() / 2 + 0.25f;
            for (int k = 0; k < 4; k++) {
                float dx = k % 2 == 0 ? -hw : hw, dy = k < 2 ? -hh : hh;
                int px = screenX((float) (s.x() + dx * Math.cos(r) - dy * Math.sin(r))), py = screenY((float) (s.y() + dx * Math.sin(r) + dy * Math.cos(r)));
                c.g.fill(px - 2, py - 2, px + 2, py + 2, 0xFF000000);
                c.g.fill(px - 1, py - 1, px + 1, py + 1, 0xFFFFFFFF);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0 || !on(c)) return false;
            List<CapeArt.Sticker> all = CapeArt.stickers(cape.get());
            float px = capeX(c), py = capeY(c);
            int now = selected.getAsInt(), hit = now >= 0 && now < all.size() && all.get(now).over(px, py) ? now : -1;
            for (int i = all.size() - 1; i >= 0 && hit < 0; i--) if (all.get(i).over(px, py)) hit = i;
            if (hit < 0) return true;
            if (hit != now) { clickSound(); select.accept(hit); }
            fromX = px - all.get(hit).x();
            fromY = py - all.get(hit).y();
            moving = true;
            midX = midY = false;
            return true;
        }

        @Override public void drag(Ctx c) {
            JsonObject l = layer();
            if (!moving || l == null) return;
            float nx = capeX(c) - fromX, ny = capeY(c) - fromY;
            midX = Math.abs(nx - 5) < 0.3f;   // it holds on to the middle
            midY = Math.abs(ny - 8) < 0.3f;
            move(l, midX ? 5 : nx, midY ? 8 : ny);
        }

        private static void move(JsonObject l, float nx, float ny) {
            l.addProperty("x", Math.round(Math.max(0, Math.min(10, nx)) * 10));
            l.addProperty("y", Math.round(Math.max(0, Math.min(16, ny)) * 10));
        }

        @Override public void release(Ctx c) { moving = false; }

        @Override public boolean key(Ctx c, int key) {
            JsonObject l = layer();
            if (Widgets.TextBox.focused != null || l == null || key < 262 || key > 265) return false;   // right, left, down, up
            float nx = vantage.remote.Live.num(l, "x") / 10f, ny = vantage.remote.Live.num(l, "y") / 10f;
            move(l, nx + (key == 262 ? 0.1f : key == 263 ? -0.1f : 0), ny + (key == 264 ? 0.1f : key == 265 ? -0.1f : 0));
            return true;
        }
    }

    /** What clicking the cape does while drawing. */
    public enum Tool { PAINT, FILL, ERASE, PICK }

    /** The cape with squares to colour in. Right click rubs out. */
    public static final class Draw extends Flat {
        /** What's picked now; kept while the page is built again. */
        public static Tool tool = Tool.PAINT;
        public static int brush = 1, color = 0xFFFFFF;
        public static boolean mirror;

        private int lastX, lastY;
        private boolean rubbing;

        public Draw(int h, Supplier<JsonObject> cape) { super(h, cape); }

        private int cell(float v, int most) { return Math.max(0, Math.min(most - 1, (int) Math.floor(v))); }

        private int cellX(Ctx c) { return cell(capeX(c) * CapeArt.ART_W / 10, CapeArt.ART_W); }

        private int cellY(Ctx c) { return cell(capeY(c) * CapeArt.ART_H / 16, CapeArt.ART_H); }

        @Override public void render(Ctx c) {
            cape(c);
            for (int i = 1; i < CapeArt.ART_W; i++) { int px = screenX(i * 10f / CapeArt.ART_W); c.g.fill(px, y, px + 1, y + capeH(), i == CapeArt.ART_W / 2 ? 0x60FFFFFF : 0x1CFFFFFF); }
            for (int i = 1; i < CapeArt.ART_H; i++) { int py = screenY(i * 16f / CapeArt.ART_H); c.g.fill(left(), py, left() + capeW(), py + 1, 0x1CFFFFFF); }
            if (!on(c)) return;
            int size = tool == Tool.FILL || tool == Tool.PICK ? 1 : brush, bx = cellX(c) - (size - 1) / 2, by = cellY(c) - (size - 1) / 2;
            int x1 = screenX(Math.max(0, bx) * 10f / CapeArt.ART_W), y1 = screenY(Math.max(0, by) * 16f / CapeArt.ART_H);
            int x2 = screenX(Math.min(CapeArt.ART_W, bx + size) * 10f / CapeArt.ART_W), y2 = screenY(Math.min(CapeArt.ART_H, by + size) * 16f / CapeArt.ART_H);
            c.g.outline(x1, y1, x2 - x1 + 1, y2 - y1 + 1, 0xFFFFFFFF);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b > 1 || !on(c)) return false;
            int[] px = CapeArt.art(cape.get());
            lastX = cellX(c);
            lastY = cellY(c);
            rubbing = b == 1 || tool == Tool.ERASE;
            int at = lastY * CapeArt.ART_W + lastX;
            if (b == 0 && tool == Tool.PICK) {
                if (px[at] != 0) { color = px[at] & 0xFFFFFF; tool = Tool.PAINT; clickSound(); c.screen.requestRebuild(); }
                return true;
            }
            if (b == 0 && tool == Tool.FILL) {
                fill(px, at, 0xFF000000 | color);
                if (mirror) fill(px, lastY * CapeArt.ART_W + CapeArt.ART_W - 1 - lastX, 0xFF000000 | color);
                CapeArt.art(cape.get(), px);
                lastX = -1;
                return true;
            }
            dab(px, lastX, lastY);
            CapeArt.art(cape.get(), px);
            return true;
        }

        @Override public void drag(Ctx c) {
            if (lastX < 0 || tool == Tool.PICK) return;
            int nx = cellX(c), ny = cellY(c);
            if (nx == lastX && ny == lastY) return;
            int[] px = CapeArt.art(cape.get());
            int steps = Math.max(Math.abs(nx - lastX), Math.abs(ny - lastY));   // a fast mouse skips squares
            for (int i = 1; i <= steps; i++) dab(px, lastX + Math.round((nx - lastX) * (float) i / steps), lastY + Math.round((ny - lastY) * (float) i / steps));
            lastX = nx;
            lastY = ny;
            CapeArt.art(cape.get(), px);
        }

        private void dab(int[] px, int cx, int cy) {
            for (int dy = 0; dy < brush; dy++) for (int dx = 0; dx < brush; dx++) {
                int ax = cx - (brush - 1) / 2 + dx, ay = cy - (brush - 1) / 2 + dy;
                if (ax < 0 || ay < 0 || ax >= CapeArt.ART_W || ay >= CapeArt.ART_H) continue;
                px[ay * CapeArt.ART_W + ax] = rubbing ? 0 : 0xFF000000 | color;
                if (mirror) px[ay * CapeArt.ART_W + CapeArt.ART_W - 1 - ax] = rubbing ? 0 : 0xFF000000 | color;
            }
        }

        /** Colours every square that touches this one and looks the same. */
        private static void fill(int[] px, int at, int to) {
            int was = px[at];
            if (was == to) return;
            java.util.ArrayDeque<Integer> todo = new java.util.ArrayDeque<>(List.of(at));
            while (!todo.isEmpty()) {
                int i = todo.pop();
                if (px[i] != was) continue;
                px[i] = to;
                int cx = i % CapeArt.ART_W;
                if (cx > 0) todo.push(i - 1);
                if (cx < CapeArt.ART_W - 1) todo.push(i + 1);
                if (i >= CapeArt.ART_W) todo.push(i - CapeArt.ART_W);
                if (i < px.length - CapeArt.ART_W) todo.push(i + CapeArt.ART_W);
            }
        }
    }
}
