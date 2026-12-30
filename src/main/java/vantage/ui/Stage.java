package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import vantage.Vantage;
import vantage.badge.Capes;
import vantage.badge.Wings;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.compat.VScreen;
import vantage.config.Prefs;
import vantage.remote.Live;

import java.util.ArrayList;
import java.util.List;

/** What the main menu and the accounts screen share (2.0.1): the place behind them, the buttons, and people standing in it. */
abstract class Stage extends VScreen {
    /** Its pieces are laid out for a screen of 960 x 540; this is how much smaller (or a little bigger) yours is. */
    float u = 1;
    final List<Button> buttons = new ArrayList<>();
    private static boolean noPlayer;

    static class Button {
        final String label;
        final Theme.Icon icon;
        final Runnable action;
        final int x, y, w, h;
        /** 0 plain, 1 filled with the accent, 2 quiet: small text in grey, 3 always ours, 4 red: takes something away or isn't safe. */
        final int kind;
        /** A second line, and what clicking the right end does with it. */
        String line;
        Runnable straight;
        float hover;
        boolean centred;

        Button(String label, Theme.Icon icon, int kind, Runnable action, int x, int y, int w, int h) {
            this.label = label;
            this.icon = icon;
            this.kind = kind;
            this.action = action;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        Button centred() { centred = true; return this; }

        boolean over(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; }

        /** The arrow at the right end goes straight in, the rest opens the list. */
        boolean overArrow(double mx, double my) { return straight != null && over(mx, my) && mx >= x + w - arrow(); }

        int arrow() { return Math.max(24, h * 3 / 4); }
    }

    Stage(String title) { super(Component.literal(title)); }

    int px(double design) { return (int) Math.round(design * u); }

    int left() { return Math.max(16, Math.round(width * 67 / 960f)); }

    /** Where something at this height of the 540 high drawing goes. */
    int down(double design) { return (int) Math.round(design * height / 540); }

    int across(double design) { return (int) Math.round(design * width / 960); }

    void measure() { u = Math.max(0.5f, Math.min(1.2f, Math.min(width / 960f, height / 540f))); }

    // The column on the left of the accounts screen and of switching to one
    int panelW() { return Math.max(170, px(220)); }

    int rowH() { return Math.max(17, px(27)); }

    /** Under the logo, the name and the line below it, however small the window is. */
    int rowY(int i) {
        int said = Math.max(10, down(75)) + px(60) + px(18) + Math.round(9 * Math.max(1.5f, 2.5f * u)) + px(7) + 9;
        return Math.max(down(205), said + 2) + i * (rowH() + Math.max(2, px(4)));
    }

    /** Whether the friends panel may open over this. */
    boolean panelFits() { return true; }

    static boolean moves() { return Prefs.Appearance.ANIMATIONS.on(); }

    // ------------------------------------------------------------------ the place

    @Override protected void drawBackground(Gfx g, int mx, int my, float delta) {
        colours();
        SceneArt.Pic own = Scenes.now() == Scenes.OWN ? SceneArt.own() : null;
        if (own != null) {
            own.cover(g, 0, 0, width, height, 0xFFFFFFFF);
            return;
        }
        SceneLoader.update();
        float there = SceneLoader.there();
        if (there > 0) drawPanorama(g, delta);
        if (there < 1) g.fill(0, 0, width, height, Theme.alpha(0x0A111C, Math.round(255 * (1 - there))));
    }

    /** "Colours match the place": these screens only. */
    static void colours() { Theme.place = Prefs.Appearance.SCENE_COLOUR.on() ? Scenes.COLORS[Scenes.now()] : 0; }

    /** Dark behind the words on the left, clearing toward the middle, and a little at the bottom. */
    void shade(Gfx g) {
        int far = Math.round(width * 0.58f), step = Math.max(2, far / 72);
        for (int x = 0; x < far; x += step) {
            float k = x / (float) far, a = k < 0.48f ? 0xD8 + (0x80 - 0xD8) * k / 0.48f : 0x80 * (1 - (k - 0.48f) / 0.52f);
            g.fill(x, 0, Math.min(far, x + step), height, Theme.alpha(0x0A111C, Math.round(a)));
        }
        g.fillGradient(0, height - down(97), width, height, 0x000A111C, 0xA00A111C);
    }

    void version(Gfx g, Font font) { version(g, font, 0); }

    /** Lower when something in a small window ends at under. */
    void version(Gfx g, Font font, int under) {
        Theme.textFlat(g, font, Brand.NAME + " " + Mc.minecraftVersion() + " (v" + Vantage.VERSION.split("\\+")[0] + ")", left(), Math.max(height - 23, under + 4), 0x80FFFFFF);
    }

    // ------------------------------------------------------------------ people

    /** Facing you, a little to the right; minus this for someone on the right, so they face the middle. */
    static final int FRONT = 22;

    /**
     * Someone standing with their feet at (cx, feet), this tall. cape and wings are ids, or "" for none. light: 15 is full.
     */
    void person(Gfx g, Accounts.Who who, String cape, String wings, float turn, int cx, int feet, int tall, int light) {
        if (noPlayer) return;
        int h = Math.round(tall * 1.2f), w = Math.round(h * 0.95f), x = cx - w / 2, y = feet - Math.round(h * 0.922f);
        try {
            if (who == null) {
                g.player(net.minecraft.client.resources.DefaultPlayerSkin.get(new java.util.UUID(0, 0)), turn, false, null, x, y, w, h, 15, true);
                return;
            }
            var skin = Accounts.skin(who);
            var c = cape.isEmpty() ? null : Live.byId("capes", cape);
            var back = wings.isEmpty() ? null : Live.byId("wings", wings);
            g.player(c == null ? skin : Capes.on(skin, c), turn, false, back == null ? null : Wings.of(back), x, y, w, h, light, false);
        } catch (RuntimeException | LinkageError e) {
            Vantage.LOG.warn("Couldn't draw a player on the main menu", e);
            noPlayer = true;
        }
    }

    void person(Gfx g, Accounts.Who who, float turn, int cx, int feet, int tall, int light) {
        boolean you = who != null && who.equals(Accounts.current());
        String cape = who == null || !Prefs.Community.CAPES.on() ? "" : Accounts.wears(who, false), wings = who == null || !Prefs.Community.SHOW_WINGS.on() ? "" : Accounts.wears(who, true);
        if (you) {   // only what you may wear shows, as in the game
            if (vantage.ui.pages.LockerPage.wearing(false) == null) cape = "";
            if (vantage.ui.pages.LockerPage.wearing(true) == null) wings = "";
        }
        person(g, who, cape, wings, turn, cx, feet, tall, light);
    }

    static float sway() { return moves() ? 5f * (float) Math.sin(System.currentTimeMillis() % 9000 / 9000.0 * Math.PI * 2) : 0; }

    // ------------------------------------------------------------------ buttons

    static void icon(Gfx g, Theme.Icon icon, float cx, float cy, float size, int color) {
        g.push();
        g.translate(cx - 4 * size, cy - 4 * size);
        g.scale(size, size);
        Theme.icon(g, icon, 0, 0, color);
        g.pop();
    }

    static void words(Gfx g, Font f, String s, float x, float y, float size, int color) {
        float p = g.pixelScale();
        // letters stand on a line 7 units down: that line goes on a whole screen pixel, or a row of every letter is lost
        float down = Face.smooth() ? 7 * size : 0;
        g.push();
        g.translate(Math.round(x * p) / p, Math.round((y + down) * p) / p - down);
        g.scale(size, size);
        Theme.textFlat(g, f, s, 0, 0, color);
        g.pop();
    }

    static boolean gameButtons() { return Prefs.Appearance.TITLE_BUTTONS.i() == 1; }

    void draw(Gfx g, Font font, Button b, int mx, int my) {
        boolean over = b.over(mx, my);
        b.hover += ((over ? 1f : 0f) - b.hover) * (moves() ? 0.3f : 1f);
        if (gameButtons() && b.kind != 3) {
            // Minecraft's own button and letters
            g.sprite(over ? "widget/button_highlighted" : "widget/button", b.x, b.y, b.w, b.h);
            Face.with(0, () -> Theme.centered(g, font, b.label, b.x + b.w / 2, b.y + (b.h - 8) / 2, 0xFFFFFFFF));
            return;
        }
        int color = Theme.TEXT, quiet = Theme.LABEL;
        if (b.kind == 1) {
            Theme.box(g, b.x, b.y, b.w, b.h, Theme.shade(Theme.accent(), 0xFFFFFFFF, 0.22f * b.hover));
            Theme.frame(g, b.x, b.y, b.w, b.h, 0, Theme.shade(Theme.accent(), 0xFFFFFFFF, 0.45f));
            color = Theme.onAccent();
            quiet = Theme.mix(color, Theme.accent(), 0.22f);
        } else if (b.kind == 4) Theme.frame(g, b.x, b.y, b.w, b.h, Theme.mix(0xC03A1620, 0xE05A1F2A, b.hover), Theme.mix(Theme.alpha(Theme.BAD, 0x70), Theme.BAD, b.hover));
        else Theme.frame(g, b.x, b.y, b.w, b.h, Theme.mix(0xD9111C2D, 0xF026344C, b.hover), Theme.mix(0x1CFFFFFF, Theme.accent(), b.hover));
        int mid = b.y + b.h / 2;
        if (b.line != null) {
            int col = Math.round(b.h * 0.96f);
            float big = b.h >= 48 ? 1.5f : b.h >= 34 ? 1.25f : 1f, small = b.h >= 48 ? 1f : 0.75f;
            icon(g, b.icon, b.x + col / 2f, mid, b.h >= 48 ? 3 : b.h >= 30 ? 2 : 1.5f, color);
            float high = 8 * big + (b.h >= 48 ? 6 : 4) + 8 * small, top = mid - high / 2;
            boolean straight = b.overArrow(mx, my);
            words(g, font, b.label, b.x + col, top, big, color);
            words(g, font, Theme.fit(font, b.line, Math.round((b.w - col - b.arrow() - 2) / small)), b.x + col, top + high - 8 * small, small, straight ? color : quiet);
            if (b.straight != null) {
                if (straight) Theme.box(g, b.x + b.w - b.arrow() + 1, b.y + 1, b.arrow() - 2, b.h - 2, b.kind == 1 ? 0x38FFFFFF : 0x1CFFFFFF);
                icon(g, Theme.Icon.GO, b.x + b.w - b.arrow() / 2f, mid, b.h >= 48 ? 1.5f : 1f, straight ? color : quiet);
            }
            return;
        }
        if (b.label.isEmpty()) {
            if (b.icon != null) icon(g, b.icon, b.x + b.w / 2f, mid, 1, color);
        } else if (b.centred || b.icon == null) {
            int tw = Theme.width(font, b.label) + (b.icon == null ? 0 : 14), x = b.x + (b.w - tw) / 2;
            int c = b.kind == 2 ? Theme.mix(Theme.LABEL, Theme.TEXT, b.hover) : color;
            if (b.icon != null) { Theme.icon(g, b.icon, x, mid - 4, c); x += 14; }
            if (b.kind == 1) Theme.textFlat(g, font, b.label, x, mid - 4, c);
            else Theme.text(g, font, b.label, x, mid - 4, c);
        } else {
            float size = b.h >= 30 ? 1.5f : 1f;
            int in = b.w >= 110 ? 14 : 8;
            icon(g, b.icon, b.x + in + 4 * size, mid, size, color);
            Theme.text(g, font, Theme.fit(font, b.label, b.w - in - Math.round(8 * size) - 8), b.x + in + Math.round(8 * size) + (b.w >= 110 ? 11 : 6), mid - 4, color);
        }
    }

    @Override protected boolean onClick(double mx, double my, int button, boolean doubled) {
        if (button != 0) return false;
        for (Button b : List.copyOf(buttons)) if (b.over(mx, my)) {
            Widget.clickSound();
            (b.overArrow(mx, my) && !gameButtons() ? b.straight : b.action).run();
            return true;
        }
        return false;
    }

    @Override public boolean isPauseScreen() { return false; }

    static Font font() { return Minecraft.getInstance().font; }
}
