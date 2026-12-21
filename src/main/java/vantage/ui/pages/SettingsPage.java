package vantage.ui.pages;

import vantage.ui.Theme;

/** Settings (1.3.4-beta.12): profiles, fight tracking (beta.13), how Vantage looks, performance (FPS boost and the Optimizer together, 1.3.6-beta.18) the rest, and the account switcher (1.3.14), as tabs of one page. */
public final class SettingsPage extends Tabbed {
    public static final int PROFILES = 0, COMBAT = 1, LOOK = 2, PERFORMANCE = 3, GENERAL = 4, ACCOUNTS = 5;

    SettingsPage() {
        super("Settings", Theme.Icon.GEAR, new String[]{"Profiles", "Combat", "Look", "Performance", "General", "Accounts"},
                new ProfilesPage(), new CombatPage(), new AppearancePage(), new PerformancePage(), new GeneralPage(), new AccountsPage());
    }

    /** This page on a tab. */
    public SettingsPage at(int t) {
        selectTab(t);
        return this;
    }
}
