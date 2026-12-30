package vantage.ui.pages;

import vantage.config.Option;
import vantage.hud.HudModule;
import vantage.remote.DefaultProfile;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.List;

/** Settings for one HUD module: its own options, then its look and when it shows. Where it goes is set in Edit layout. */
public final class ModulePage extends Page {
    private final HudModule m;

    public ModulePage(HudModule m) { this.m = m; }

    HudModule module() { return m; }

    @Override public String title() { return m.displayName(); }

    @Override public Theme.Icon icon() { return m.icon(); }

    @Override public String subtitle() { return m.description; }

    /** The mod was locked off while its page was open, or something links to it. */
    @Override public boolean gone() { return !m.listed(); }

    /** Which rows there are: turning something on can bring up its settings. */
    @Override public int shape() {
        int h = 1;
        for (Option<?> o : m.ownOptions()) h = h * 31 + (m.matters(o) ? 1 : 0);
        for (Option<?> o : m.lookOptions()) h = h * 31 + (m.matters(o) ? 1 : 0);
        return h;
    }

    /** The element as it looks with these settings, on a dark box. */
    private static final class Preview extends Widget {
        private final HudModule m;

        Preview(HudModule m) {
            super(44);
            this.m = m;
        }

        /** Tall elements get a taller box, so they aren't tiny in it. */
        @Override public void measure(net.minecraft.client.gui.Font f) { h = Math.max(44, Math.min(90, m.outerHeight(f) + 12)); }

        @Override public void render(Ctx c) {
            Theme.frame(c.g, x, y, w, h, 0x50000000, Theme.BORDER);
            ModsPage.Tile.preview(c, m, x, y, w, h);
        }
    }

    /** Asked once more: when, or 0. */
    private long sureAt;

    private boolean sure() { return System.currentTimeMillis() - sureAt < 4000; }

    @Override public boolean searchable() { return true; }

    @Override public List<Tool> tools(MenuScreen s) {
        List<Tool> t = new ArrayList<>();
        if (m.brackets != null) t.add(new Tool(Theme.Icon.TYPE, "Give every text mod these brackets and this colouring", false, () -> sameText(s)));
        if (m.matters(m.corner)) t.add(new Tool(Theme.Icon.HUD, "Give every HUD mod these corners", false, () -> {
            for (HudModule o : vantage.hud.Hud.MODULES) {
                o.corner.set(m.corner.i());
                o.cornerSize.set(m.cornerSize.i());
            }
            s.toast("Every HUD mod now has these corners.");
        }));
        t.add(new Tool(Theme.Icon.MOVE, "Move it on your screen", false, () -> {
            m.enabled.set(true);
            vantage.compat.Mc.setScreen(new vantage.hud.HudEditorScreen(s).select(m));
        }));
        t.add(new Tool(Theme.Icon.RESET, sure() ? "Click again to reset it" : "Reset its settings and place", sure(), () -> reset(s)));
        return t;
    }

    private void sameText(MenuScreen s) {
        for (HudModule o : vantage.hud.Hud.MODULES) {
            if (o.brackets == null) continue;
            o.oneColour.set(m.oneColour.on());
            o.bracketed.set(m.bracketed.on());
            o.brackets.set(m.brackets.i());
        }
        s.toast("Every text mod now has these brackets and colouring.");
    }

    private void reset(MenuScreen s) {
        if (!sure()) { sureAt = System.currentTimeMillis(); return; }
        sureAt = 0;
        // all of it as in the owner's default profile, its place on screen too
        for (List<Option<?>> l : List.of(m.ownOptions(), m.lookOptions(), m.visibilityOptions())) l.forEach(DefaultProfile::reset);
        m.resetLayout();
        s.toast(vantage.ui.MenuEdits.word(m.displayName()) + " is back to how it started.");
        s.requestRebuild();
    }

    /** Which switches have their settings folded out, by id. Kept while the game runs. */
    private static final java.util.Set<String> OPEN = new java.util.HashSet<>();

    private void fold(MenuScreen s, Layout l, vantage.config.BoolOption o, List<Option<?>> under) {
        l.fold(o, rows(under), OPEN.contains(o.id), () -> {
            if (!OPEN.remove(o.id)) OPEN.add(o.id);
            s.requestRebuild();
        });
    }

    private List<Option<?>> rows(List<Option<?>> all) {
        List<Option<?>> l = new ArrayList<>();
        for (Option<?> o : all) if (m.matters(o)) l.add(o);
        return l;
    }

    @Override public void build(MenuScreen s, Layout l) {
        l.tight();
        l.card(null);
        l.row(Widgets.option(m.enabled), new Preview(m));
        l.end();

        for (HudModule.Group g : m.groups()) {
            List<Option<?>> rows = rows(g.options());
            if (rows.isEmpty()) continue;
            l.card(g.title());
            l.options(rows);
            l.end();
        }

        // the ones that go with a switch are folded under it
        List<Option<?>> panel = new ArrayList<>(List.of(m.bgWidth, m.bgHeight, m.bgColor, m.opacity, m.border, m.borderColor));
        List<Option<?>> look = m.lookOptions();
        panel.retainAll(look);
        l.card("Look");
        for (Option<?> o : rows(look)) {
            if (panel.contains(o) || o == m.chromaSpeed || o == m.brackets) continue;
            if (o == m.background) fold(s, l, m.background, panel);
            else if (o == m.chroma) fold(s, l, m.chroma, List.of(m.chromaSpeed));
            else if (o == m.bracketed) fold(s, l, m.bracketed, List.of(m.brackets));
            else l.add(Widgets.option(o));
        }
        l.end();

        l.card("When it shows");
        l.options(m.visibilityOptions());
        l.end();
    }
}
