package vantage.hud;

import vantage.ui.Theme;

/** How long you've been in this world or server. Idea from EvergreenHUD; written for Vantage. */
public final class PlayTime extends InfoLine {
    final vantage.config.ChoiceOption format = own(new vantage.config.ChoiceOption("hud.playtime.format", "Format", "How the time is written", 0, "3:25:07", "3h 25m", "205 min"));
    final vantage.config.ChoiceOption since = own(new vantage.config.ChoiceOption("hud.playtime.since", "Count from", "What the time counts from", 0, "Joining this server", "Starting the game"));
    // 1.3.14
    final vantage.config.ChoiceOption word = own(new vantage.config.ChoiceOption("hud.playtime.word", "Label text", "The word in front", 0, "Playing", "Session", "Time", "Online"));
    final vantage.config.BoolOption secs = own(new vantage.config.BoolOption("hud.playtime.secs", "Seconds", "Show the seconds in 3:25:07", true));

    private static final long STARTED = System.currentTimeMillis();

    PlayTime() { super("playtime", "Play time", "How long you've been on this server or world", 8, -42); }

    @Override public Theme.Icon icon() { return Theme.Icon.PLAY; }

    @Override String label() { return word.text(); }

    @Override String template() { return switch (format.i()) { case 1 -> "00h 00m"; case 2 -> "0000 min"; default -> secs.on() ? "00:00:00" : "00:00"; }; }

    @Override String value(boolean p) {
        long s;
        if (p) s = 3 * 60 * 60 + 25 * 60 + 7;
        else {
            long from = since.i() == 1 ? STARTED : vantage.tweaks.Tweaks.joinedAt();
            if (from <= 0) return null;
            s = (System.currentTimeMillis() - from) / 1000;
        }
        return switch (format.i()) {
            case 1 -> (s / 3600) + "h " + (s / 60 % 60) + "m";
            case 2 -> (s / 60) + " min";
            default -> !secs.on() ? String.format("%d:%02d", s / 3600, s / 60 % 60) : String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
        };
    }
}
