package vantage.hud;

import net.minecraft.client.Minecraft;
import vantage.config.BoolOption;
import vantage.ui.Theme;

/** The in-game day and time. Idea from EvergreenHUD's Day and In Game Time; written for Vantage. */
public final class DayHud extends InfoLine {
    final BoolOption time = own(new BoolOption("hud.day.time", "Time of day", "Also show the in-game time, like 13:30", true));

    final BoolOption twelve = own(new BoolOption("hud.day.twelve", "12-hour time", "Show 1:30 PM instead of 13:30", false));
    final BoolOption moon = own(new BoolOption("hud.day.moon", "Moon phase", "Also show tonight's moon, like Full moon", false));
    final BoolOption dayWord = own(new BoolOption("hud.day.word", "Day or night", "Also show whether it's day or night", false));

    // 1.3.14
    final vantage.config.BoolOption showDay = own(new vantage.config.BoolOption("hud.day.count", "Day number", "The number of the day", true));
    final vantage.config.BoolOption until = own(new vantage.config.BoolOption("hud.day.until", "Time to night or day", "Also show how long until night, or until morning", false));
    final vantage.config.BoolOption fromZero = own(new vantage.config.BoolOption("hud.day.zero", "Count from day 0", "Start at day 0 like the F3 screen", false));

    private static final String[] MOONS = {"Full moon", "Waning gibbous", "Last quarter", "Waning crescent", "New moon", "Waxing crescent", "First quarter", "Waxing gibbous"};

    DayHud() { super("day", "Day and time", "The in-game day and time of day", 8, -60); }

    @Override public Theme.Icon icon() { return Theme.Icon.BULB; }

    @Override String label() { return showDay.on() ? "Day" : ""; }

    /** Leaves off the separator when the day number is hidden. */
    private String join(String s) { return showDay.on() ? s : s.startsWith(" \u00b7 ") ? s.substring(3) : s.isEmpty() ? "-" : s; }

    @Override String template() { return join((showDay.on() ? "00000" : "") + (time.on() ? " · 00:00" + (twelve.on() ? " PM" : "") : "") + (dayWord.on() ? " · Night" : "") + (moon.on() ? " · Waning crescent" : "") + (until.on() ? " · night in 00:00" : "")); }

    @Override String value(boolean p) {
        long ticks;
        if (p) ticks = 24000L * 41 + 7500;
        else {
            var level = Minecraft.getInstance().level;
            if (level == null) return null;
            ticks = vantage.compat.Mc.dayTime(level);
        }
        long day = ticks / 24000L + (fromZero.on() ? 0 : 1);
        StringBuilder sb = new StringBuilder(showDay.on() ? String.valueOf(day) : "");
        long tod = Math.floorMod(ticks + 6000, 24000L); // tick 0 is 06:00
        if (time.on()) {
            long hh = tod / 1000, mm = tod % 1000 * 60 / 1000;
            if (twelve.on()) sb.append(" · ").append(hh % 12 == 0 ? 12 : hh % 12).append(String.format(":%02d", mm)).append(hh < 12 ? " AM" : " PM");
            else sb.append(" · ").append(String.format("%02d:%02d", hh, mm));
        }
        long dayTick = Math.floorMod(ticks, 24000L);
        if (dayWord.on()) sb.append(dayTick >= 12542 && dayTick < 23460 ? " · Night" : " · Day");
        if (moon.on()) sb.append(" · ").append(MOONS[(int) Math.floorMod(ticks / 24000L, 8L)]);
        if (until.on()) {
            boolean night = dayTick >= 12542 && dayTick < 23460;
            long left = Math.floorMod((night ? 23460 : 12542) - dayTick, 24000L) / 20;
            sb.append(night ? " · day in " : " · night in ").append(left / 60).append(String.format(":%02d", left % 60));
        }
        return join(sb.toString());
    }
}
