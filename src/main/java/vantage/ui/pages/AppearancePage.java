package vantage.ui.pages;

import vantage.config.Option;
import vantage.config.Prefs;
import vantage.hud.HudModule;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/** Colours, how the menus look, and how they feel. */
public final class AppearancePage extends Page {
    @Override public String title() { return "Appearance"; }

    @Override public Theme.Icon icon() { return Theme.Icon.BRUSH; }

    /** Ready-made looks: the accent and the menu's glass. */
    private static final String[] THEMES = {"Overglow", "Midnight", "Crimson", "Emerald", "Violet", "Sunset", "Rose", "Mono"};
    private static final int[][] THEME_COLORS = {{0xFF8F9BFF, 0xFF0E1724}, {0xFF6C8CFF, 0xFF0A0D1C}, {0xFFFF4D5E, 0xFF170B0E}, {0xFF2FD180, 0xFF0A1512},
            {0xFFA56BFF, 0xFF120C1C}, {0xFFFF9A3D, 0xFF17100A}, {0xFFFF7AB6, 0xFF180D14}, {0xFFE6ECF5, 0xFF101113}};

    private static int themeNow() {
        for (int i = 0; i < THEMES.length; i++)
            if (Prefs.Appearance.ACCENT.get() == THEME_COLORS[i][0] && Prefs.Appearance.GLASS.get() == THEME_COLORS[i][1]) return i;
        return -1;
    }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Theme");
        a.add(new Widgets.Chips(THEMES, AppearancePage::themeNow, i -> {
            Prefs.Appearance.ACCENT.set(THEME_COLORS[i][0]);
            Prefs.Appearance.GLASS.set(THEME_COLORS[i][1]);
        }));
        options(a, Prefs.Appearance.ACCENT, Prefs.Appearance.GLASS);
        if (vantage.ui.Cosmetics.anyTheme()) a.add(Widgets.option(Prefs.Appearance.EXCLUSIVE_THEME));
        a.end();

        a.card("Menu style");
        options(a, Prefs.Appearance.MENU_FONT, Prefs.Appearance.HUD_FONT, Prefs.Appearance.MENU_SCALE, Prefs.Appearance.OPACITY, Prefs.Appearance.ROUNDED, Prefs.Appearance.RADIUS);
        a.end();

        a.card("Corners of every HUD mod");
        a.add(new Widgets.Chips(HudModule.CORNERS, HudModule::everyCorner, HudModule::everyCorner));
        a.end();

        b.card("Overglow screens");
        options(b, Prefs.Appearance.TITLE_MENU, Prefs.Appearance.SHOW_FAVORITES, Prefs.Appearance.PAUSE_MENU, Prefs.Appearance.SERVER_LIST, Prefs.Appearance.MENUS,
                Prefs.Appearance.KEY_MENU, Prefs.Appearance.HUD_LOOK, Prefs.Appearance.INVENTORIES, Prefs.Appearance.CORNER, vantage.config.Extras.Quit.CONFIRM);
        b.end();

        b.card("Behind the menu");
        options(b, Prefs.Appearance.BLUR, Prefs.Appearance.DIM);
        b.end();

        b.card("Animations");
        options(b, Prefs.Appearance.ANIMATIONS, Prefs.Appearance.ANIM_SPEED);
        b.end();

        a.card("Reset");
        a.add(new Widgets.Button("Reset the look", Theme.Icon.RESET, false, () -> {
            for (Option<?> o : new Option<?>[]{Prefs.Appearance.ACCENT, Prefs.Appearance.GLASS, Prefs.Appearance.EXCLUSIVE_THEME, Prefs.Appearance.MENU_FONT, Prefs.Appearance.HUD_FONT, Prefs.Appearance.MENU_SCALE,
                    Prefs.Appearance.OPACITY, Prefs.Appearance.ROUNDED, Prefs.Appearance.RADIUS, Prefs.Appearance.TITLE_MENU, Prefs.Appearance.SHOW_FAVORITES, Prefs.Appearance.PAUSE_MENU,
                    Prefs.Appearance.SERVER_LIST, Prefs.Appearance.MENUS, Prefs.Appearance.KEY_MENU, Prefs.Appearance.HUD_LOOK, Prefs.Appearance.INVENTORIES, Prefs.Appearance.CORNER, Prefs.Appearance.BLUR, Prefs.Appearance.DIM, Prefs.Appearance.ANIMATIONS, Prefs.Appearance.ANIM_SPEED}) o.reset();
            for (HudModule m : vantage.hud.Hud.MODULES) { m.corner.reset(); m.cornerSize.reset(); }
            s.toast("The look is back to default.");
            s.requestRebuild();
        }));
        l.join(a, b);
    }

    private static void options(Layout l, Option<?>... os) {
        for (Option<?> o : os) l.add(Widgets.option(o));
    }
}
