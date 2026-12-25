package vantage.ui;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.Font;
import vantage.badge.Capes;
import vantage.remote.Live;

/** Widgets for what the owner makes: pictures, colour swatches, capes, bars and brackets (1.3.15-beta.4). */
public final class MoreWidgets {
    private MoreWidgets() {}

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

    /** A theme or cape as a card: its look, its name, and a line; click to use it. */
    public static final class LookCard extends Widget {
        private final JsonObject item;
        private final boolean cape, on, owned;
        private final Runnable click;

        public LookCard(JsonObject item, boolean cape, boolean on, boolean owned, Runnable click) {
            super(cape ? 62 : 40);
            this.item = item;
            this.cape = cape;
            this.on = on;
            this.owned = owned;
            this.click = click;
        }

        @Override public void render(Ctx c) {
            Theme.card(c.g, x, y, w, h, on ? Theme.mix(Theme.accent(), 0xFF0F1620, 0.7f) : hoverColor(c, Theme.ROW, Theme.ROW_HOVER), on || hover > 0.5f);
            if (cape) c.g.blit(Capes.texture(item), x + (w - 25) / 2, y + 5, 25, 40, 1, 1, 10, 16, 64, 32, owned ? 0xFFFFFFFF : 0x80FFFFFF);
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

        @Override public String tooltip(Ctx c) { return owned ? on ? "You're using this. Click to take it off" : "Click to use it" : "You don't have this one yet"; }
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
