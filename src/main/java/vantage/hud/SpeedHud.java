package vantage.hud;

import net.minecraft.client.Minecraft;
import vantage.config.BoolOption;
import vantage.ui.Theme;

/** How fast you move, in blocks per second. Idea from EvergreenHUD; written for Vantage. */
public final class SpeedHud extends InfoLine {
    final BoolOption vertical = own(new BoolOption("hud.speed.vertical", "Count up and down", "Include falling and jumping, not just walking", false));

    final vantage.config.ChoiceOption unit = own(new vantage.config.ChoiceOption("hud.speed.unit", "Unit", "How speed is measured", 0, "Blocks a second", "km/h", "mph"));
    final vantage.config.IntOption decimals = own(new vantage.config.IntOption("hud.speed.decimals", "Decimals", "How exact the number is", 2, 0, 3, 1, String::valueOf));

    // 1.3.14
    final vantage.config.IntOption smooth = own(new vantage.config.IntOption("hud.speed.smooth", "Smoothing", "How much the number is evened out", 5, 0, 9, 1, v -> v == 0 ? "Off" : String.valueOf(v)));
    final vantage.config.BoolOption unitWord = own(new vantage.config.BoolOption("hud.speed.unitWord", "Show unit", "Write b/s, km/h or mph after the number", true));
    final vantage.config.BoolOption top = own(new vantage.config.BoolOption("hud.speed.top", "Top speed", "Also show your fastest since you joined", false));
    final vantage.config.BoolOption hideStill = own(new vantage.config.BoolOption("hud.speed.hideStill", "Hide when still", "Only show it while you're moving", false));

    private String unitText() { return !unitWord.on() ? "" : switch (unit.i()) { case 1 -> " km/h"; case 2 -> " mph"; default -> " b/s"; }; }

    private double factor() { return switch (unit.i()) { case 1 -> 3.6; case 2 -> 2.23694; default -> 1; }; }

    private double best;

    private String topText(double v) { return top.on() ? " (" + String.format("%." + decimals.i() + "f", v * factor()) + ")" : ""; }

    @Override public boolean active() {
        if (!hideStill.on()) return true;
        value(false);
        return speed > 0.05;
    }

    private double lastX, lastY, lastZ, speed;
    private long lastTick = -1, joined;
    private Object body;

    /** Further than this in a tick is a teleport, not a speed (an elytra with rockets does about 3 blocks). */
    private static final double TELEPORT = 10;

    /** Blocks a second for a move, or -1 when it says nothing: a teleport, a respawn, or too long since the last look. */
    static double moved(double dx, double dy, double dz, long ticks) {
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return ticks <= 0 || ticks > 5 || d > TELEPORT * ticks ? -1 : d * 20 / ticks;
    }

    SpeedHud() { super("speed", "Speed", "How fast you're moving, in blocks per second", 8, -96); stackedAt(2, -6, 52); }

    @Override public Theme.Icon icon() { return Theme.Icon.GAUGE; }

    @Override String label() { return "Speed"; }

    @Override String room(String v) { return Steady.room(v, unit.i() == 0 ? 2 : 3); }

    @Override String value(boolean p) {
        if (p) return String.format("%." + decimals.i() + "f", 5.61 * factor()) + unitText() + topText(7.13);
        var pl = Minecraft.getInstance().player;
        if (pl == null) return null;
        long t = pl.tickCount;
        if (joined != vantage.tweaks.Tweaks.joinedAt()) { joined = vantage.tweaks.Tweaks.joinedAt(); best = 0; }
        if (t != lastTick || pl != body) {
            double dx = pl.getX() - lastX, dy = vertical.on() ? pl.getY() - lastY : 0, dz = pl.getZ() - lastZ;
            double now = pl != body ? -1 : moved(dx, dy, dz, t - lastTick);
            double keep = smooth.i() / 10.0;
            if (now >= 0) speed = speed * keep + now * (1 - keep);   // a little smoothing so it doesn't flicker
            else if (pl != body || t - lastTick > 5) speed = 0;      // after a teleport it stays what it was
            best = Math.max(best, speed);
            body = pl;
            lastX = pl.getX();
            lastY = pl.getY();
            lastZ = pl.getZ();
            lastTick = t;
        }
        return String.format("%." + decimals.i() + "f", speed * factor()) + unitText() + topText(best);
    }
}
