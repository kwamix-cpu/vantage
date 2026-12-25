package vantage.ui;

import com.google.gson.JsonObject;
import vantage.compat.Gfx;
import vantage.config.Prefs;
import vantage.remote.Live;

/** The owner's seasonal look behind the menu: snow, leaves, petals, confetti or hearts drifting down. */
final class Seasonal {
    private Seasonal() {}

    static JsonObject look() {
        if (!Prefs.Community.LOOKS.on()) return null;
        var all = Live.all("looks");
        return all.isEmpty() ? null : all.get(0);
    }

    private static final int COUNT = 70;

    static void draw(Gfx g, int w, int h) {
        JsonObject look = look();
        if (look == null || !Prefs.Appearance.ANIMATIONS.on()) return;
        draw(g, look, w, h, COUNT);
    }

    /** The same in a box, to show what a look is. */
    static void box(Gfx g, JsonObject look, int x, int y, int w, int h, int count) {
        g.enableScissor(x, y, x + w, y + h);
        g.push();
        g.translate(x, y);
        draw(g, look, w, h, count);
        g.pop();
        g.disableScissor();
    }

    private static void draw(Gfx g, JsonObject look, int w, int h, int count) {
        String kind = Live.str(look, "kind");
        int color = 0xFF000000 | Live.color(look, "color", 0xFFFFFF);
        double t = System.currentTimeMillis() % 3_600_000L / 1000.0;
        for (int i = 0; i < count; i++) {
            // each one's place comes from its number and the clock, so nothing has to be kept
            double seed = i * 12.9898, speed = 12 + (i * 7 % 13);
            int x = (int) Math.floorMod((long) (frac(Math.sin(seed) * 43758.5453) * w + Math.sin(t * 0.7 + i) * 10), (long) Math.max(1, w));
            int y = (int) ((frac(Math.sin(seed * 1.7) * 24634.6345) * h + t * speed) % (h + 10)) - 5;
            int c = Theme.fade(kind.equals("Confetti") ? Theme.PALETTE[i % Theme.PALETTE.length] : color, 0.35f + i % 5 * 0.12f);
            switch (kind) {
                case "Leaves", "Petals" -> { g.fill(x, y, x + 3, y + 1, c); g.fill(x + 1, y + 1, x + 4, y + 2, c); }
                case "Confetti" -> g.fill(x, y, x + 2, y + 3, c);
                case "Hearts" -> { g.fill(x, y, x + 2, y + 2, c); g.fill(x + 3, y, x + 5, y + 2, c); g.fill(x, y + 2, x + 5, y + 3, c); g.fill(x + 1, y + 3, x + 4, y + 4, c); g.fill(x + 2, y + 4, x + 3, y + 5, c); }
                default -> g.fill(x, y, x + 1 + i % 2, y + 1 + i % 2, c);
            }
        }
    }

    private static double frac(double v) { return v - Math.floor(v); }
}
