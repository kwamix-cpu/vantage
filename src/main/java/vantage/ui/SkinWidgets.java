package vantage.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.function.Supplier;

/** What Cosmetics > Skins is made of (2.0.1). */
public final class SkinWidgets {
    private SkinWidgets() {}

    private static final int H = 158, FOOT = 42;

    /** A skin: head and chest, its name, and which arms it has. */
    public static final class Card extends Widget {
        private final String name, line;
        private final Supplier<PlayerSkin> skin;
        private final boolean on, worn;
        private final Runnable click, remove;
        private boolean broken;

        /** remove: takes it out of the list, or null when it can't be. */
        public Card(String name, String line, Supplier<PlayerSkin> skin, boolean on, boolean worn, Runnable click, Runnable remove) {
            super(H);
            this.name = name;
            this.line = line;
            this.skin = skin;
            this.on = on;
            this.worn = worn;
            this.click = click;
            this.remove = remove;
        }

        @Override public String words() { return name; }

        private boolean overRemove(Ctx c) { return remove != null && over(c) && Theme.inside(c.mx, c.my, x + w - 17, y + 4, 13, 13); }

        @Override public void render(Ctx c) {
            Theme.frame(c.g, x, y, w, h, on ? Theme.alpha(Theme.accent(), 0x40) : hoverColor(c, Theme.ROW, Theme.ROW_HOVER), on ? Theme.accent() : hover > 0.5f ? Theme.BORDER_HOT : Theme.BORDER);
            if (!broken) try {
                c.g.bust(skin.get(), 22, x + 2, y + 2, w - 4, h - FOOT - 2);
            } catch (RuntimeException | LinkageError e) {
                vantage.Vantage.LOG.warn("Couldn't draw a skin", e);
                broken = true;
            }
            c.g.fill(x + 1, y + h - FOOT, x + w - 1, y + h - FOOT + 1, on ? Theme.alpha(Theme.accent(), 0x80) : Theme.LINE);
            Theme.centered(c.g, c.font, Theme.fit(c.font, name, w - 12), x + w / 2, y + h - FOOT + 9, Theme.TEXT);
            boolean hot = over(c) && !on;
            Theme.centered(c.g, c.font, hot ? "Click to try it" : line, x + w / 2, y + h - FOOT + 24, worn ? Theme.GOOD : hot ? Theme.TEXT : Theme.LABEL);
            if (remove != null && over(c)) {
                boolean at = overRemove(c);
                Theme.box(c.g, x + w - 17, y + 4, 13, 13, at ? Theme.BAD : 0xC0101820);
                Theme.icon(c.g, Theme.Icon.CLOSE, x + w - 15, y + 6, Theme.TEXT);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            clickSound();
            if (overRemove(c)) remove.run();
            else click.run();
            return true;
        }

        @Override public String tooltip(Ctx c) { return overRemove(c) ? "Take it out of your skins" : null; }
    }

    /** Adds a skin file. */
    public static final class Add extends Widget {
        private final Runnable choose;

        public Add(Runnable choose) { super(H); this.choose = choose; }

        @Override public void render(Ctx c) {
            Theme.box(c.g, x, y, w, h, Theme.alpha(Theme.accent(), Math.round(14 * hoverAnim(c))));
            int col = Theme.alpha(Theme.accent(), hover > 0.5f ? 0xFF : 0xA0);
            for (int i = 0; i < w; i += 6) { int e = Math.min(4, w - i); c.g.fill(x + i, y, x + i + e, y + 1, col); c.g.fill(x + i, y + h - 1, x + i + e, y + h, col); }
            for (int i = 0; i < h; i += 6) { int e = Math.min(4, h - i); c.g.fill(x, y + i, x + 1, y + i + e, col); c.g.fill(x + w - 1, y + i, x + w, y + i + e, col); }
            int cx = x + w / 2, cy = y + 59;
            c.g.fill(cx - 10, cy - 3, cx + 11, cy + 4, Theme.accentSoft());
            c.g.fill(cx - 3, cy - 10, cx + 4, cy + 11, Theme.accentSoft());
            Theme.centered(c.g, c.font, "Add a skin file", cx, y + 84, Theme.TEXT);
            Theme.centered(c.g, c.font, "or drop it here", cx, y + 104, Theme.LABEL);
        }

        private float hoverAnim(Ctx c) { hoverColor(c, 0, 0); return hover; }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            clickSound();
            choose.run();
            return true;
        }
    }

    /** Regular or slim arms. */
    public static final class Arms extends Widget {
        private final Runnable changed;

        public Arms(Runnable changed) { super(22); this.changed = changed; }

        @Override public void render(Ctx c) {
            int one = (w - 4) / 2;
            for (int i = 0; i < 2; i++) {
                int bx = x + i * (one + 4);
                boolean on = Skins.slimArms() == (i == 1), hot = Skins.trying() != null && Theme.inside(c.mx, c.my, bx, y, one, h);
                Theme.frame(c.g, bx, y, one, h, on ? Theme.alpha(Theme.accent(), 0x40) : hot ? Theme.ROW_HOVER : 0, on ? Theme.accent() : hot ? Theme.BORDER_HOT : Theme.BORDER);
                Theme.centered(c.g, c.font, i == 0 ? "Regular" : "Slim", bx + one / 2, y + 7, on ? 0xFFFFFFFF : hot ? Theme.TEXT : Theme.LABEL);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0 || Skins.trying() == null) return false;
            clickSound();
            Skins.slimArms(c.mx >= x + w / 2);
            changed.run();
            return true;
        }

        @Override public String tooltip(Ctx c) { return Skins.trying() == null ? "Pick a skin first" : null; }
    }

    /** What happened after Apply. */
    public static final class Said extends Widget {
        private final String text;
        private final boolean bad;

        public Said(String text, boolean bad) { super(12); this.text = text; this.bad = bad; }

        @Override public void measure(Font f) { h = Theme.wrap(f, text, w - 4).size() * 12 + 4; }

        @Override public void render(Ctx c) {
            var lines = Theme.wrap(c.font, text, w - 4);
            for (int i = 0; i < lines.size(); i++) Theme.text(c.g, c.font, lines.get(i), x + 2, y + 2 + i * 12, bad ? Theme.WARN : Theme.GOOD);
        }
    }
}
