package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import vantage.compat.Gfx;
import vantage.compat.Mc;

import java.util.List;

/** Switching to, adding and removing an account (2.0.2): one of them stands in the light, and what's going on is in the column on the left. */
abstract class AccountFlow extends Stage {
    private static final String BOX = "account.box";

    final Screen parent;
    /** Whose it is, or null for one that's still to come. */
    final Accounts.Who who;
    /** What went wrong, or null. */
    volatile String wrong;
    String typed = "";
    private float light;
    private final Widget.Ctx ctx = new Widget.Ctx();
    private final Widgets.TextBox name = box(false), secret = box(true).secret(), blank = new Widgets.TextBox(BOX, "Password", () -> "", s -> {}, 32, null);

    AccountFlow(String title, Accounts.Who who, Screen parent) {
        super(title);
        this.who = who;
        this.parent = parent;
    }

    private Widgets.TextBox box(boolean password) {
        return new Widgets.TextBox(BOX, password ? "Password" : "Name", () -> typed, s -> { typed = s; typedNow(); }, password ? 32 : 16, null);
    }

    // ------------------------------------------------------------------ what each one says

    abstract String heading();

    abstract String status();

    /** How much light is on them, 0 to 1. */
    abstract float lit();

    /** The middle of the column. */
    abstract void middle(Gfx g, Font f, int mx, int my);

    /** Puts the buttons there. */
    abstract void place();

    /** 0 while nothing is typed here, 1 for a name, 2 for a password. */
    int typing() { return 0; }

    /** Enter, or the button that does the same. */
    void enter() {}

    void typedNow() {}

    /** Red light: something went wrong, or is about to be taken away. */
    boolean red() { return wrong != null; }

    // ------------------------------------------------------------------ the screen

    @Override protected final void init() { layout(); }

    final void layout() {
        measure();
        buttons.clear();
        place();
    }

    /** Another screen on top would call it off. */
    @Override boolean panelFits() { return false; }

    int buttonH() { return Math.max(20, px(30)); }

    int lastY() { return rowY(5) + px(6); }

    /** The button at the bottom, and the one above it. */
    void bottom(String label, Theme.Icon icon, int kind, Runnable action) { buttons.add(new Button(label, icon, kind, action, left(), lastY(), panelW(), buttonH()).centred()); }

    void above(String label, Theme.Icon icon, int kind, Runnable action) {
        buttons.add(new Button(label, icon, kind, action, left(), lastY() - buttonH() - Math.max(3, px(6)), panelW(), buttonH()).centred());
    }

    /** One of a few ways to go on, with what it means under it. */
    void choice(int i, String label, String line, Theme.Icon icon, int kind, Runnable action) {
        int h = Math.max(26, px(44));
        Button b = new Button(label, icon, kind, action, left(), rowY(0) + i * (h + Math.max(3, px(6))), panelW(), h);
        b.line = line;
        buttons.add(b);
    }

    @Override protected final void draw(Gfx g, int mx, int my, float delta) {
        colours();
        Font f = font();
        shade(g);
        boolean red = red();
        light += ((red ? 0 : lit()) - light) * (moves() ? 0.12f : 1f);

        int cx = across(590), feet = Math.min(down(463), height - 50);
        SceneArt.glow(g, cx, feet, px(280), px(72), Theme.tint(red ? Theme.BAD : Theme.accent(), Math.round(red ? 0x90 : 0x40 + 0xA0 * light)));
        person(g, who, FRONT + sway(), cx, feet, px(290), 6 + Math.round(9 * light));

        int x = left(), w = panelW(), top = Math.max(10, down(75));
        Logo.draw(g, x, top, px(60), 1);
        float size = Math.min(Math.max(1.5f, 2.5f * u), (w + px(20)) / (float) Math.max(1, Theme.width(f, heading())));
        int ny = top + px(60) + px(18);
        words(g, f, heading(), x, ny, size, Theme.TEXT);
        Theme.text(g, f, status(), x, ny + Math.round(9 * size) + px(7), red ? 0xFFFF8F9B : Theme.accentSoft());
        ctx.g = g;
        ctx.font = f;
        ctx.mx = mx;
        ctx.my = my;
        ctx.dt = delta / 20f;
        middle(g, f, mx, my);
        for (Button b : buttons) draw(g, f, b, mx, my);
        version(g, f, lastY() + buttonH());
    }

    void lines(Gfx g, Font f, String words, int y, int color) {
        List<String> all = Theme.wrap(f, words, panelW());
        for (int i = 0; i < all.size(); i++) Theme.text(g, f, all.get(i), left(), y + i * 10, color);
    }

    /** The box for the name or the password. quiet shows nothing at all while typing. */
    void typeBox(boolean quiet) {
        Widgets.TextBox b = typing() == 1 ? name : quiet ? blank : secret;
        b.x = left();
        b.y = rowY(2);
        b.w = panelW();
        b.h = boxH();
        b.render(ctx);
    }

    private int boxH() { return Math.max(18, rowH()); }

    void focus() {
        typed = "";
        Widgets.TextBox.focused = BOX;
    }

    static void unfocus() { if (BOX.equals(Widgets.TextBox.focused)) Widgets.TextBox.focused = null; }

    /** One step: done, being done with three dots taking turns, still to come, or where it went wrong. */
    void row(Gfx g, Font f, int at, String name, int i, int step) {
        int x = left(), y = rowY(at), w = panelW(), h = rowH(), ty = y + (h - 8) / 2;
        boolean bad = wrong != null, done = !bad && i < step, now = !bad && i == step;
        Theme.frame(g, x, y, w, h, bad ? 0xD93A1620 : now ? 0xF026344C : 0xD9111C2D, bad ? Theme.alpha(Theme.BAD, 0x90) : now ? Theme.accent() : 0x1CFFFFFF);
        if (done || bad) Theme.icon(g, bad ? Theme.Icon.CLOSE : Theme.Icon.CHECK, x + 9, ty, bad ? 0xFFFF8F9B : 0xFF62EFC1);
        else Theme.dot(g, x + 13, ty + 4, 2, now ? Theme.accentSoft() : Theme.DIM);
        Theme.text(g, f, Theme.fit(f, name, w - 24 - (now ? 28 : 8)), x + 24, ty, done || now || bad ? Theme.TEXT : Theme.LABEL);
        if (!now) return;
        long turn = moves() ? System.currentTimeMillis() / 250 % 3 : -1;
        for (int d = 0; d < 3; d++) g.fill(x + w - 21 + d * 5, ty + 3, x + w - 19 + d * 5, ty + 5, d == turn || turn < 0 ? Theme.TEXT : 0x50FFFFFF);
    }

    /** All steps, or the one that went wrong and why. */
    void steps(Gfx g, Font f, String[] names, int step) {
        String bad = wrong;
        if (bad == null) {
            for (int i = 0; i < names.length; i++) row(g, f, i, names[i], i, step);
            return;
        }
        int i = Math.min(step, names.length - 1);
        row(g, f, 0, names[i], i, step);
        lines(g, f, bad, rowY(1) + 4, Theme.TEXT);
    }

    /** For the narrator, which wants the game's own thread. */
    static void say(String words) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.getNarrator().saySystemQueued(Component.literal(words)));
    }

    // ------------------------------------------------------------------ typing

    @Override protected boolean onClick(double mx, double my, int button, boolean doubled) {
        if (super.onClick(mx, my, button, doubled)) return true;
        if (typing() == 0 || !Theme.inside(mx, my, left(), rowY(2), panelW(), boxH())) return false;
        ctx.mx = (int) mx;
        ctx.my = (int) my;
        return (typing() == 1 ? name : secret).click(ctx, button);
    }

    @Override protected boolean onKey(int key) {
        if (typing() == 0 || key == 256) return false;   // Esc closes
        if (key == 257 || key == 335) {
            enter();
            return true;
        }
        return (typing() == 1 ? name : secret).key(ctx, key);
    }

    @Override protected boolean onChar(int cp) { return typing() != 0 && (typing() == 1 ? name : secret).typed(ctx, cp); }

    @Override public void onClose() { Mc.setScreen(parent); }

    @Override public void removed() {
        typed = "";
        unfocus();
        super.removed();
    }
}
