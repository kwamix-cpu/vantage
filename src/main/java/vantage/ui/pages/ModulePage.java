package vantage.ui.pages;

import net.minecraft.client.Minecraft;
import vantage.config.Option;
import vantage.hud.HudEditorScreen;
import vantage.hud.HudModule;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;
import vantage.compat.Mc;

import java.util.ArrayList;
import java.util.List;

/** Settings for one HUD module: its own options, then size, look and placement. */
public final class ModulePage extends Page {
    private final HudModule m;

    public ModulePage(HudModule m) { this.m = m; }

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

    @Override public String headButton() { return sure() ? "Sure?" : "Reset settings"; }

    @Override public void headClicked(MenuScreen s) {
        if (!sure()) { sureAt = System.currentTimeMillis(); return; }
        sureAt = 0;
        for (Option<?> o : m.ownOptions()) o.reset();
        for (Option<?> o : m.lookOptions()) o.reset();
        for (Option<?> o : m.visibilityOptions()) o.reset();
        m.resetLayout();
        s.toast(vantage.ui.MenuEdits.word(m.displayName()) + " is back to how it started.");
        s.requestRebuild();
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

        l.card("Look");
        List<Widget> look = new ArrayList<>();
        for (Option<?> o : rows(m.lookOptions())) look.add(Widgets.option(o));
        if (m.brackets != null) look.add(new Widgets.Button("Same text look on all", Theme.Icon.BRUSH, false, () -> {
            for (HudModule o : vantage.hud.Hud.MODULES) {
                if (o.brackets == null) continue;
                o.oneColour.set(m.oneColour.on());
                o.bracketed.set(m.bracketed.on());
                o.brackets.set(m.brackets.i());
            }
            s.toast("Every text mod now has these brackets and colouring.");
        }));
        l.cells(look);
        l.end();

        l.card("When it shows");
        l.options(m.visibilityOptions());
        l.end();

        l.card("Placement");
        l.cells(List.of(Widgets.option(m.anchor),
                new Widgets.Button("Move on screen", Theme.Icon.MOVE, true, () -> Mc.setScreen(new HudEditorScreen(s))),
                new Widgets.Button("Reset placement", Theme.Icon.RESET, false, () -> { m.resetLayout(); s.toast(vantage.ui.MenuEdits.word(m.displayName()) + " is back in its starting place."); })));
        l.end();
    }
}
