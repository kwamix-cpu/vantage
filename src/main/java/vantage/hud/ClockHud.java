package vantage.hud;

import vantage.config.BoolOption;
import vantage.ui.Theme;

import java.time.LocalTime;

/** The real time on your computer. Idea from EvergreenHUD; written for Vantage. */
public final class ClockHud extends InfoLine {
    final BoolOption twelve = own(new BoolOption("hud.clock.twelve", "12-hour clock", "Show 3:45 PM instead of 15:45", false));
    final BoolOption seconds = own(new BoolOption("hud.clock.seconds", "Seconds", "Show the seconds too", false));

    final vantage.config.ChoiceOption date = own(new vantage.config.ChoiceOption("hud.clock.date", "Date", "Also show the date", 0, "None", "Weekday", "21/12", "12/21", "21 Dec"));
    final BoolOption timeLabel = own(new BoolOption("hud.clock.timeLabel", "\"Time\" label", "Write \"Time\" in front", false));

    ClockHud() { super("clock", "Clock", "The real time on your computer", 2, 70); }

    @Override public Theme.Icon icon() { return Theme.Icon.BULB; }

    @Override String label() { return timeLabel.on() ? "Time" : ""; }

    private String datePart(java.time.LocalDate d) {
        return switch (date.i()) {
            case 1 -> d.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) + " ";
            case 2 -> String.format("%02d/%02d ", d.getDayOfMonth(), d.getMonthValue());
            case 3 -> String.format("%02d/%02d ", d.getMonthValue(), d.getDayOfMonth());
            case 4 -> d.getDayOfMonth() + " " + d.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) + " ";
            default -> "";
        };
    }

    @Override String template() { return (date.i() == 0 ? "" : date.i() == 4 ? "00 Mmm " : date.i() == 1 ? "Www " : "00/00 ") + (seconds.on() ? "00:00:00" : "00:00") + (twelve.on() ? " PM" : ""); }

    @Override String value(boolean p) {
        LocalTime t = p ? LocalTime.of(15, 45, 12) : LocalTime.now();
        String dp = datePart(p ? java.time.LocalDate.of(2026, 12, 21) : java.time.LocalDate.now());
        int h = t.getHour();
        String hh = twelve.on() ? String.valueOf(h % 12 == 0 ? 12 : h % 12) : String.format("%02d", h);
        String s = hh + String.format(":%02d", t.getMinute()) + (seconds.on() ? String.format(":%02d", t.getSecond()) : "");
        return dp + (twelve.on() ? s + (h < 12 ? " AM" : " PM") : s);
    }
}
