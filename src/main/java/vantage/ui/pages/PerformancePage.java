package vantage.ui.pages;

import vantage.compat.Mc;
import vantage.compat.Vanadium;
import vantage.config.Prefs;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/** How Vantage draws its own things, so they cost less FPS (under Connection until 1.3.17-beta.10). */
final class PerformancePage extends Page {
    @Override public String title() { return "Performance"; }

    @Override public Theme.Icon icon() { return Theme.Icon.BOLT; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        if (Vanadium.there()) {
            c[0].card("Game FPS");
            c[0].add(new Widgets.ActionRow("Vanadium", "Overglow's FPS mod. Auto Setup picks the best settings for your PC", "Open", true, () -> {
                var to = Vanadium.settings(Mc.screen());
                if (to == null) s.toast("Couldn't open Vanadium. It's also under Options, Video Settings.");
                else Mc.setScreen(to);
            }));
            c[0].end();
        }
        c[0].card("Overglow HUD");
        c[0].add(Widgets.option(Prefs.Performance.HUD_PICTURE, s::requestRebuild));
        if (Prefs.Performance.HUD_PICTURE.on() || searching) c[0].add(Widgets.option(Prefs.Performance.HUD_REFRESH));
        c[0].add(Widgets.option(Prefs.Performance.HUD_BATCH));
        c[0].add(Widgets.option(Prefs.Performance.TEXT_CACHE));
        c[0].end();
        c[1].card("Players");
        c[1].add(Widgets.option(Prefs.Performance.NAMETAG_REUSE));
        c[1].add(Widgets.option(Prefs.Performance.MOVING_CAPES));
        c[1].end();
        l.join(c);
    }
}
