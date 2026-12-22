package vantix.ui.pages;

import vantix.config.Prefs;
import vantix.config.Settings;
import vantix.perf.Engine;
import vantix.ui.Layout;
import vantix.ui.MenuScreen;
import vantix.ui.Page;
import vantix.ui.Theme;
import vantix.ui.Widgets;

import java.util.List;

/** The engine's own switches, how this menu looks when Vantage isn't there to decide, and starting over. */
final class EnginePage extends Page {
    private boolean sure;

    @Override public String title() { return "Advanced"; }

    @Override public Theme.Icon icon() { return Theme.Icon.GEAR; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        List<Engine.Switch> switches = Engine.switches();
        int half = (switches.size() + 1) / 2;
        c[0].card("Engine");
        if (!Engine.there()) c[0].add(new Widgets.InfoRow("Engine", "", () -> "Your own Polydium runs instead"));
        for (Engine.Switch o : switches.subList(0, half)) c[0].add(new Widgets.SwitchRow(o.name(), "", o::on, o::flip));
        c[0].end();
        if (half < switches.size()) {
            c[1].card("");
            for (Engine.Switch o : switches.subList(half, switches.size())) c[1].add(new Widgets.SwitchRow(o.name(), "", o::on, o::flip));
            c[1].end();
        }
        if (!Settings.VANTAGE) {
            c[1].card("This menu");
            Rows.options(c[1], Prefs.Appearance.ACCENT, Prefs.Appearance.OPACITY, Prefs.Appearance.MENU_SCALE, Prefs.Appearance.BLUR,
                    Prefs.Appearance.ANIMATIONS, Prefs.Appearance.SOUNDS);
            c[1].end();
        }
        c[0].card("Reset");
        c[0].add(new Widgets.ActionRow("Reset Vantix's settings", "", sure ? "Sure?" : "Reset", false, () -> {
            if (sure) {
                Settings.resetAll();
                s.toast("Vantix's boosts and distances are back to default.");
            }
            sure = !sure;
            s.requestRebuild();
        }));
        c[0].end();
        l.join(c);
    }
}
