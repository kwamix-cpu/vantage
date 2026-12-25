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
                new Part("How you're doing", "Overview", "Your wins and last fights", Theme.Icon.HOME, Pages.OVERVIEW),
                new Part(null, "Coach", "What to work on next", Theme.Icon.BULB, Pages.COACH),
                new Part(null, "Skill Tier", "Your tier in every gamemode", Theme.Icon.STAR, Pages.PROFILE),
                new Part(null, "Leaderboard", "The best players this season", Theme.Icon.LIST, Pages.LEADERBOARD),
                new Part("Your fights", "Replays", "Watch your fights again in 3D", Theme.Icon.FILM, Pages.FIGHT_LOGS),
                new Part(null, "Fights", "Every fight you saved", Theme.Icon.SWORD, Pages.FIGHTS),
                new Part(null, "Opponents", "Players you met", Theme.Icon.PEOPLE, Pages.OPPONENTS),
                new Part(null, "Recordings", "Your videos", Theme.Icon.REC, Pages.RECORDINGS));
    }
}
