package vantage.ui.pages;

import vantage.config.Extras;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/** Every sound Vantage makes (under General and Connection until 1.3.17-beta.10). */
final class SoundsPage extends Page {
    @Override public String title() { return "Sounds"; }

    @Override public Theme.Icon icon() { return Theme.Icon.NOTE; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Menu");
        options(a, Prefs.Appearance.SOUNDS, Prefs.Appearance.CLICK_VOLUME, Prefs.Appearance.CLICK_PITCH);
        a.end();
        a.card("Instant sounds");
        options(a, Prefs.Tweaks.INSTANT_MACE, Prefs.Tweaks.INSTANT_ANCHOR);
        a.end();
        b.card("Kill, death and win sounds");
        options(b, Extras.Cues.ENABLED, Extras.Cues.KILL, Extras.Cues.DEATH, Extras.Cues.VOLUME);
        b.end();
        l.join(a, b);
        CrosshairPage.hitTiers(l);
    }

    private static void options(Layout l, Option<?>... os) { for (Option<?> o : os) l.add(Widgets.option(o)); }
}
