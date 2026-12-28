package vantage.ui.pages;

import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;

/** Everything about your fights in one place (1.3.15-beta.7); five side menu pages before. */
final class StatsPage extends Tabbed {
    /** Your 3D replays. */
    static final class Replays extends Page {
        @Override public String title() { return "Replays"; }

        @Override public Theme.Icon icon() { return Theme.Icon.FILM; }

        @Override public boolean showsFights() { return true; }

        @Override public void build(MenuScreen s, Layout l) { CoachPage.replays(s, l); }
    }

    StatsPage() {
        super("Stats", Theme.Icon.SIGNAL,
                new Part("Overview", Pages.OVERVIEW),
                new Part("Coach", Pages.COACH),
                new Part("Skill Tier", Pages.PROFILE),
                new Part("Leaderboard", Pages.LEADERBOARD),
                new Part("Replays", Pages.FIGHT_LOGS),
                new Part("Fights", Pages.FIGHTS),
                new Part("Opponents", Pages.OPPONENTS),
                new Part("Recordings", Pages.RECORDINGS));
    }
}
