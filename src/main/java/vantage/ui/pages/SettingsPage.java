package vantage.ui.pages;

import vantage.ui.Theme;

/** Settings: everything that isn't a mod of its own, a tab for each kind (1.3.17-beta.10; tiles before). Accounts are behind your name on top. */
public final class SettingsPage extends Tabbed {
    public static final int GENERAL = 0, LOOK = 1, SOUNDS = 2, COMBAT = 3, CONNECTION = 4, PERFORMANCE = 5, REPLAYS = 6, PROFILES = 7;

    SettingsPage() {
        super("Settings", Theme.Icon.GEAR,
                new Part("General", new GeneralPage()),
                new Part("Look", new AppearancePage()),
                new Part("Sounds", new SoundsPage()),
                new Part("Combat", new CombatPage()),
                new Part("Connection", new ConnectionPage()),
                new Part("Performance", new PerformancePage()),
                new Part("Replays", new ReplayPage()),
                new Part("Profiles", new ProfilesPage()));
    }

    /** This page on a tab. */
    public SettingsPage at(int t) {
        selectTab(t);
        return this;
    }
}
