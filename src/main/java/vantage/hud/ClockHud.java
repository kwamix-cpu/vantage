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

    // 1.3.14
    final vantage.config.ChoiceOption zone = own(new vantage.config.ChoiceOption("hud.clock.zone", "Time zone", "Your computer's time, or UTC", 0, "Yours", "UTC"));
    final vantage.config.BoolOption blink = own(new vantage.config.BoolOption("hud.clock.blink", "Blinking colon", "The : blinks each second", false));
    final vantage.config.BoolOption ampm = own(new vantage.config.BoolOption("hud.clock.ampm", "AM / PM", "Write AM or PM on the 12-hour clock", true));

    ClockHud() { super("clock", "Clock", "The real time on your computer", 8, -78); stackedAt(2, -6, 70); }

    @Override public Theme.Icon icon() { return Theme.Icon.CLOCK; }

    @Override boolean likeKeys() { return true; }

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

    /** The colon is there when it blinks, too. */
    private String solid = "";

    @Override String room(String v) { return Steady.room(solid, 2); }

    @Override String value(boolean p) {
        LocalTime t = p ? LocalTime.of(15, 45, 12) : (zone.i() == 1 ? LocalTime.now(java.time.ZoneOffset.UTC) : LocalTime.now());
        String dp = datePart(p ? java.time.LocalDate.of(2026, 12, 21) : zone.i() == 1 ? java.time.LocalDate.now(java.time.ZoneOffset.UTC) : java.time.LocalDate.now());
        int h = t.getHour();
        String hh = twelve.on() ? String.valueOf(h % 12 == 0 ? 12 : h % 12) : String.format("%02d", h);
        String s = hh + String.format(":%02d", t.getMinute()) + (seconds.on() ? String.format(":%02d", t.getSecond()) : "");
        String ap = twelve.on() && ampm.on() ? h < 12 ? " AM" : " PM" : "";
        solid = dp + s + ap;
        if (blink.on() && !p && t.getSecond() % 2 == 1) s = s.replace(':', ' ');
        return dp + s + ap;
    }
}
