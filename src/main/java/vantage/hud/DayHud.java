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

    private static final String[] MOONS = {"Full moon", "Waning gibbous", "Last quarter", "Waning crescent", "New moon", "Waxing crescent", "First quarter", "Waxing gibbous"};

    DayHud() { super("day", "Day and time", "The in-game day and time of day", 8, -60); }

    @Override public Theme.Icon icon() { return Theme.Icon.BULB; }

    @Override String label() { return "Day"; }

    @Override String template() { return "00000" + (time.on() ? " · 00:00" + (twelve.on() ? " PM" : "") : "") + (dayWord.on() ? " · Night" : "") + (moon.on() ? " · Waning crescent" : ""); }

    @Override String value(boolean p) {
        long ticks;
        if (p) ticks = 24000L * 41 + 7500;
        else {
            var level = Minecraft.getInstance().level;
            if (level == null) return null;
            ticks = vantage.compat.Mc.dayTime(level);
        }
        long day = ticks / 24000L + 1;
        StringBuilder sb = new StringBuilder(String.valueOf(day));
        long tod = Math.floorMod(ticks + 6000, 24000L); // tick 0 is 06:00
        if (time.on()) {
            long hh = tod / 1000, mm = tod % 1000 * 60 / 1000;
            if (twelve.on()) sb.append(" · ").append(hh % 12 == 0 ? 12 : hh % 12).append(String.format(":%02d", mm)).append(hh < 12 ? " AM" : " PM");
            else sb.append(" · ").append(String.format("%02d:%02d", hh, mm));
        }
        long dayTick = Math.floorMod(ticks, 24000L);
        if (dayWord.on()) sb.append(dayTick >= 12542 && dayTick < 23460 ? " · Night" : " · Day");
        if (moon.on()) sb.append(" · ").append(MOONS[(int) Math.floorMod(ticks / 24000L, 8L)]);
        return sb.toString();
    }
}
