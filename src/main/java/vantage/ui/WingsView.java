package vantage.ui;

import com.google.gson.JsonObject;
import vantage.badge.Wings;
import vantage.remote.Live;

import java.util.function.Supplier;

/** The wings being made, flat. The picture on them can be dragged, and made bigger with the mouse wheel. */
public final class WingsView extends Widget {
    private final Supplier<JsonObject> photo;
    private final Supplier<JsonObject> wings;
    private boolean moving;
    private float fromX, fromY;
    private int way;

    public WingsView(int h, Supplier<JsonObject> wings, Supplier<JsonObject> photo) { super(h); this.wings = wings; this.photo = photo; }

    private int one() { return Math.min(w / 2 - 6, (h - 8) * Wings.WIDE / Wings.HIGH); }

    private int high() { return one() * Wings.HIGH / Wings.WIDE; }

    @Override public void render(Ctx c) {
        Theme.box(c.g, x, y, w, h, 0x30000000);
        Wings.Worn worn = Wings.trying(wings.get());
        int one = one(), high = high(), top = y + (h - high) / 2;
        if (worn != null) for (int i = 0; i < 2; i++) c.g.blit(worn.tex(), i == 0 ? x + w / 2 - one : x + w / 2, top, one, high,
                i == 0 ? Wings.LEFT : Wings.W - Wings.LEFT - Wings.WIDE, Wings.TOP, Wings.WIDE, Wings.HIGH, Wings.W, Wings.H, 0xFFFFFFFF);
    }

    private static int now(JsonObject o, String k, int def) { return o.has(k) ? (int) Live.num(o, k) : def; }

    private static int within(int v, int least, int most) { return Math.max(least, Math.min(most, v)); }

    @Override public boolean click(Ctx c, int b) {
        JsonObject o = photo.get();
        if (b != 0 || o == null || !Theme.inside(c.mx, c.my, x, y, w, h)) return false;
        way = c.mx < x + w / 2 ? 1 : -1;   // the right wing is the left one mirrored
        fromX = c.mx * way * 100f / one() - now(o, "x", 0);
        fromY = c.my * 100f / high() - now(o, "y", 0);
        return moving = true;
    }

    @Override public void drag(Ctx c) {
        JsonObject o = photo.get();
        if (!moving || o == null) return;
        o.addProperty("x", within(Math.round(c.mx * way * 100f / one() - fromX), -100, 100));
        o.addProperty("y", within(Math.round(c.my * 100f / high() - fromY), -100, 100));
    }

    @Override public void release(Ctx c) { moving = false; }

    @Override public boolean wheel(Ctx c, double by) {
        JsonObject o = photo.get();
        if (o == null || !Theme.inside(c.mx, c.my, x, y, w, h)) return false;
        int s = now(o, "s", 100);
        o.addProperty("s", within(by > 0 ? Math.max(s + 1, Math.round(s * 1.06f)) : Math.min(s - 1, Math.round(s / 1.06f)), 10, 400));
        return true;
    }
}
