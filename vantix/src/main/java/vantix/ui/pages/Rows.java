package vantix.ui.pages;

import vantix.config.BoolOption;
import vantix.config.Option;
import vantix.ui.Layout;
import vantix.ui.MenuScreen;
import vantix.ui.Widgets;

/** Rows of settings, as several pages lay them out. */
final class Rows {
    private Rows() {}

    static void options(Layout l, Option<?>... os) {
        for (Option<?> o : os) l.add(Widgets.option(o));
    }

    /** A switch, and the settings that go with it only while it's on (or while searching). */
    static void with(MenuScreen s, Layout l, boolean all, BoolOption on, Option<?>... more) {
        l.add(Widgets.option(on, s::requestRebuild));
        if (on.on() || all) options(l, more);
    }
}
