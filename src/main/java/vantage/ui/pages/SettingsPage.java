package vantage.ui.pages;

import vantage.ui.Theme;

/** Settings (1.3.4-beta.12): profiles, fight tracking, how Vantage looks, your connection and hit registration, replays, the rest, and the account switcher. */
public final class SettingsPage extends Tabbed {
    public static final int PROFILES = 0, COMBAT = 1, LOOK = 2, CONNECTION = 3, GENERAL = 4, ACCOUNTS = 5;

    SettingsPage() {
        super("Settings", Theme.Icon.GEAR,
                new Part("", "Profiles", "Save your setup and switch between setups", Theme.Icon.PAGE, new ProfilesPage()),
                new Part(null, "Combat", "Fight tracking, tiers and their sounds", Theme.Icon.SWORD, new CombatPage()),
                new Part(null, "Look", "Colours, theme and size of this menu", Theme.Icon.BRUSH, new AppearancePage()),
                new Part(null, "Connection", "Ping and hit registration", Theme.Icon.SIGNAL, new ConnectionPage()),
                new Part(null, "General", "Updates, privacy and the rest", Theme.Icon.GEAR, new GeneralPage()),
                new Part(null, "Accounts", "Switch or add an account", Theme.Icon.PEOPLE, new AccountsPage()),
                new Part(null, "Replays", "Recording, 3D camera and videos", Theme.Icon.REC, new ReplayPage()));
    }

    /** This page on a tab. */
    public SettingsPage at(int t) {
        selectTab(t);
        return this;
    }
}
