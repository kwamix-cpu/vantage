package vantage.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.remote.Live;

import java.util.List;

/** Your accounts standing in a row behind the main menu's glow (2.0.1): point at one to read about it, click it to play as it. */
final class AccountsScreen extends Stage {
    private final Screen parent;
    private List<Accounts.Who> all = List.of();
    /** Whose details are on the left, and who the mouse has just come to. */
    private Accounts.Who about, near;
    private long nearSince;
    /** The first of the others that's shown: two fit beside you. */
    private int from;

    AccountsScreen(Screen parent) {
        super("Accounts");
        this.parent = parent;
    }

    @Override protected void init() { layout(); }

    private void layout() {
        measure();
        all = Accounts.all();
        if (about == null || !all.contains(about)) about = all.get(0);
        from = Math.max(0, Math.min(from, all.size() - 3));
        buttons.clear();
        Font f = font();
        int x = left(), w = panelW();
        buttons.add(new Button("", Theme.Icon.POWER, 3, () -> net.minecraft.client.Minecraft.getInstance().stop(), width - 36, 14, 22, 22));
        buttons.add(new Button("Back to the menu", Theme.Icon.BACK, 1, this::onClose, x, rowY(5) + px(6), w, Math.max(20, px(30))).centred());
        if (all.size() > 3) {
            buttons.add(new Button("", Theme.Icon.LEFTA, 3, () -> { from = Math.max(0, from - 1); layout(); }, across(360) - 11, down(330), 22, 22));
            buttons.add(new Button("", Theme.Icon.GO, 3, () -> { from++; layout(); }, across(820) - 11, down(330), 22, 22));
        }
    }

    private int panelW() { return Math.max(170, px(220)); }

    private int rowH() { return Math.max(17, px(27)); }

    private int rowY(int i) { return Math.max(down(205), 10 + px(60) + 44) + i * (rowH() + Math.max(2, px(4))); }

    /** Where the people stand: other, you, other, and the one to add. */
    private int[] spot(int i) {
        return switch (i) {
            case 0 -> new int[]{across(590), Math.min(down(463), height - 50), px(290)};
            case 1 -> new int[]{across(width < 600 ? 470 : 430), down(423), px(224)};
            case 2 -> new int[]{across(750), down(423), px(224)};
            default -> new int[]{across(885), down(413), px(200)};
        };
    }

    /** Who's on this spot: you, two others, or null for nobody. */
    private Accounts.Who on(int i) {
        if (i == 0) return all.get(0);
        int k = from + i;
        return i < 3 && k < all.size() ? all.get(k) : null;
    }

    private int pointed(double mx, double my) {
        for (int i : new int[]{0, 1, 2, 3}) {
            if (i > 0 && i < 3 && on(i) == null) continue;
            int[] s = spot(i);
            if (Math.abs(mx - s[0]) < s[2] * 0.22 && my > s[1] - s[2] && my < s[1] + 6) return i;
            int[] p = plate(i);
            if (Theme.inside(mx, my, p[0], p[1], p[2], p[3])) return i;
        }
        return -1;
    }

    private int[] plate(int i) {
        int w = Math.max(92, px(118)), h = Math.max(24, px(33));
        int[] s = spot(i);
        return new int[]{Math.min(width - w - 4, s[0] - w / 2), i == 0 ? Math.min(height - h - 4, s[1] + px(12)) : s[1] + px(13), w, h};
    }

    @Override protected void draw(Gfx g, int mx, int my, float delta) {
        colours();
        if (!all.equals(Accounts.all())) layout();
        Font f = font();
        shade(g);
        int at = pointed(mx, my);
        Accounts.Who here = at < 0 || at == 3 ? null : on(at);
        if (here != near) { near = here; nearSince = System.currentTimeMillis(); }
        if (near != null && System.currentTimeMillis() - nearSince > 120) about = near;

        for (int i : new int[]{3, 1, 2, 0}) {
            Accounts.Who w = on(i);
            if (i == 3 ? !Accounts.canSwitch() : w == null) continue;
            int[] s = spot(i);
            if (i == 0) SceneArt.glow(g, s[0], s[1], px(280), px(72), Theme.alpha(Theme.accent(), 0xE0));
            else if (at == i) SceneArt.glow(g, s[0], s[1], px(200), px(50), 0x90C9D0FF);
            person(g, w, i == 0 ? 208 + sway() : 205, s[0], s[1], s[2], i == 0 || at == i ? 15 : 7);
        }
        for (int i : new int[]{3, 1, 2, 0}) plates(g, f, i, at == i);

        // who it is, on the left
        int x = left(), w = panelW();
        Logo.draw(g, x, Math.max(10, down(75)), px(60), 1);
        float size = Math.max(1.5f, 2.5f * u);
        size = Math.min(size, (w + px(20)) / (float) Math.max(1, Theme.width(f, about.name())));
        int ny = Math.max(10, down(75)) + px(60) + px(18);
        words(g, f, about.name(), x, ny, size, Theme.TEXT);
        boolean you = about.equals(all.get(0));
        String ago = Accounts.ago(about);
        Theme.text(g, f, you ? "Playing now" : ago.isEmpty() ? "Click them to switch" : "Last used " + ago.toLowerCase(java.util.Locale.ROOT), x, ny + Math.round(9 * size) + px(7), you ? 0xFF62EFC1 : Theme.LABEL);
        if (trash()) {
            int[] t = trashAt();
            boolean hot = Theme.inside(mx, my, t[0], t[1], 20, 20);
            Theme.frame(g, t[0], t[1], 20, 20, hot ? 0xE05A1F2A : 0xD9111C2D, hot ? Theme.BAD : 0x1CFFFFFF);
            Theme.icon(g, Theme.Icon.TRASH, t[0] + 6, t[1] + 6, 0xFFFF8F9B);
        }
        String none = "None yet";
        row(g, f, 0, Theme.Icon.CLOCK, "Last played", or(Accounts.where(about), none));
        row(g, f, 1, Theme.Icon.GEAR, "Settings profile", or(Accounts.profile(about), none));
        row(g, f, 2, Theme.Icon.SHIRT, "Cape", named("capes", Accounts.wears(about, false)));
        row(g, f, 3, Theme.Icon.WINGS, "Wings", named("wings", Accounts.wears(about, true)));
        int y = rowY(4);
        Theme.frame(g, x, y, w, rowH(), Theme.inside(mx, my, x, y, w, rowH()) ? 0xF026344C : 0xD9111C2D, 0x1CFFFFFF);
        Theme.icon(g, Theme.Icon.STAR, x + 9, y + (rowH() - 8) / 2, Theme.accentSoft());
        Theme.text(g, f, Theme.fit(f, "Start the game as this one", w - 58), x + 24, y + (rowH() - 8) / 2, Theme.TEXT);
        Widgets.switchKnob(g, x + w - 32, y + (rowH() - 12) / 2, Accounts.startsAs(about) ? 1 : 0, true);
        for (Button b : buttons) draw(g, f, b, mx, my);
        version(g, f);
    }

    private static String or(String s, String other) { return s == null || s.isEmpty() ? other : s; }

    private static String named(String kind, String id) {
        var o = id.isEmpty() ? null : Live.byId(kind, id);
        return o == null || !o.has("name") ? "None" : o.get("name").getAsString();
    }

    private void row(Gfx g, Font f, int i, Theme.Icon icon, String name, String value) {
        int x = left(), y = rowY(i), w = panelW(), h = rowH(), ty = y + (h - 8) / 2;
        Theme.frame(g, x, y, w, h, 0xD9111C2D, 0x1CFFFFFF);
        Theme.icon(g, icon, x + 9, ty, Theme.accentSoft());
        Theme.text(g, f, name, x + 24, ty, Theme.LABEL);
        Theme.right(g, f, Theme.fit(f, value, w - 40 - Theme.width(f, name)), x + w - 9, ty, Theme.TEXT);
    }

    private void plates(Gfx g, Font f, int i, boolean hot) {
        Accounts.Who w = on(i);
        if (i == 3 ? !Accounts.canSwitch() : w == null) return;
        int[] p = plate(i);
        boolean you = i == 0;
        if (you) Theme.box(g, p[0], p[1], p[2], p[3], Theme.accent());
        else Theme.frame(g, p[0], p[1], p[2], p[3], hot ? 0xF026344C : 0xD9111C2D, hot ? Theme.accent() : 0x1CFFFFFF);
        int color = you ? Theme.onAccent() : Theme.TEXT, quiet = you ? Theme.mix(color, Theme.accent(), 0.22f) : hot ? Theme.accentSoft() : Theme.LABEL, fy = p[1] + (p[3] - 16) / 2;
        if (w == null) icon(g, Theme.Icon.PLUS, p[0] + 14, p[1] + p[3] / 2f, 1.5f, Theme.accentSoft());
        else try {
            g.face(Accounts.skin(w), p[0] + 6, fy, 16);
        } catch (RuntimeException e) {
            // no face then
        }
        String ago = w == null ? "" : Accounts.ago(w);
        int tx = p[0] + 28, room = p[2] - 32;
        Theme.textFlat(g, f, Theme.fit(f, w == null ? "Add account" : w.name(), room), tx, p[1] + p[3] / 2 - 9, color);
        Theme.small(g, f, Theme.fit(f, w == null ? "Sign in" : you ? "Playing now" : hot || ago.isEmpty() ? "Click to switch" : ago, Math.round(room / 0.75f)), tx, p[1] + p[3] / 2 + 3, quiet);
    }

    /** Only saved accounts can be taken off, and not the one you're playing as. */
    private boolean trash() { return about != null && about.saved() != null && !about.equals(all.get(0)); }

    private int[] trashAt() { return new int[]{left() + panelW() - 20, rowY(0) - 24}; }

    @Override protected boolean onClick(double mx, double my, int button, boolean doubled) {
        if (super.onClick(mx, my, button, doubled)) return true;
        if (button != 0) return false;
        if (Theme.inside(mx, my, left(), rowY(4), panelW(), rowH())) {
            Widget.clickSound();
            Accounts.startAs(about, !Accounts.startsAs(about));
            return true;
        }
        if (trash() && Theme.inside(mx, my, trashAt()[0], trashAt()[1], 20, 20)) {
            Widget.clickSound();
            Accounts.remove(about, this);
            return true;
        }
        int at = pointed(mx, my);
        if (at < 1 || !Accounts.canSwitch()) return false;
        Widget.clickSound();
        if (at == 3) Accounts.add(this);
        else Accounts.play(on(at), this);
        return true;
    }

    @Override public void onClose() { Mc.setScreen(parent); }
}
