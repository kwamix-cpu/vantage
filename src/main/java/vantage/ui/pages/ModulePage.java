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
            super(78);
            this.m = m;
        }

        @Override public void render(Ctx c) {
            Theme.frame(c.g, x, y, w, h, 0x50000000, Theme.BORDER);
            ModsPage.Tile.preview(c, m, x, y, w, h);
        }
    }

    @Override public void build(MenuScreen s, Layout l) {
        // two columns: on/off and what it shows on the left, look and placement on the right
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card(null);
        a.add(Widgets.option(m.enabled));
        a.end();

        a.card("Preview");
        a.add(new Preview(m));
        a.end();

        // in the left column, under the on/off switch: added to the page's own layout, these rows ran
        // across both columns from the top and drew over the Look settings
        for (HudModule.Group g : m.groups()) {
            if (g.options().stream().noneMatch(m::matters)) continue;
            a.card(g.title());
            for (Option<?> o : g.options()) if (m.matters(o)) a.add(Widgets.option(o));
            a.end();
        }

        b.card("Look");
        for (Option<?> o : m.lookOptions()) if (m.matters(o)) b.add(Widgets.option(o));
        if (m.brackets != null) b.add(new Widgets.Button("Same brackets and colouring on all", Theme.Icon.BRUSH, false, () -> {
            for (HudModule o : vantage.hud.Hud.MODULES) {
                if (o.brackets == null) continue;
                o.oneColour.set(m.oneColour.on());
                o.brackets.set(m.brackets.i());
            }
            s.toast("Every text mod now has these brackets and colouring.");
        }));
        b.end();

        b.card("When it shows");
        for (Option<?> o : m.visibilityOptions()) b.add(Widgets.option(o));
        b.end();

        b.card("Placement");
        b.add(Widgets.option(m.anchor));
        b.row(new Widgets.Button("Move on screen", Theme.Icon.MOVE, true, () -> Mc.setScreen(new HudEditorScreen(s))),
                new Widgets.Button("Reset placement", Theme.Icon.RESET, false, () -> { m.resetLayout(); s.toast(m.name + " is back in its starting place."); }));
        b.add(new Widgets.Button("Reset every setting", Theme.Icon.RESET, false, () -> {
            for (Option<?> o : m.ownOptions()) o.reset();
            for (Option<?> o : m.lookOptions()) o.reset();
            for (Option<?> o : m.visibilityOptions()) o.reset();
            if (m.bracketsForPanel != null) m.bracketsForPanel.reset();
            m.resetLayout();
            s.toast(m.displayName() + " is back to how it started.");
            s.requestRebuild();
        }));
        l.join(a, b);
    }
}
