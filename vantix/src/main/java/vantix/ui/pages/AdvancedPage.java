package vantix.ui.pages;

import vantix.config.Prefs;
import vantix.config.Settings;
import vantix.ui.Layout;
import vantix.ui.MenuScreen;
import vantix.ui.Page;
import vantix.ui.Theme;
import vantix.ui.Widgets;

/** How this menu looks when Vantage isn't there to decide, and starting over. */
final class AdvancedPage extends Page {
    private boolean sure;

    @Override public String title() { return "Advanced"; }

    @Override public Theme.Icon icon() { return Theme.Icon.GEAR; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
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
