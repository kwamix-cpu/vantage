package vantage.hud;

import net.minecraft.client.Minecraft;
import vantage.config.BoolOption;
import vantage.ui.Theme;

/** How fast you move, in blocks per second. Idea from EvergreenHUD; written for Vantage. */
public final class SpeedHud extends InfoLine {
    final BoolOption vertical = own(new BoolOption("hud.speed.vertical", "Count up and down", "Include falling and jumping, not just walking", false));

    final vantage.config.ChoiceOption unit = own(new vantage.config.ChoiceOption("hud.speed.unit", "Unit", "How speed is measured", 0, "Blocks a second", "km/h", "mph"));
    final vantage.config.IntOption decimals = own(new vantage.config.IntOption("hud.speed.decimals", "Decimals", "How exact the number is", 2, 0, 3, 1, String::valueOf));

    private String unitText() { return switch (unit.i()) { case 1 -> " km/h"; case 2 -> " mph"; default -> " b/s"; }; }

    private double factor() { return switch (unit.i()) { case 1 -> 3.6; case 2 -> 2.23694; default -> 1; }; }

    private double lastX, lastY, lastZ, speed;
    private long lastTick = -1;

    SpeedHud() { super("speed", "Speed", "How fast you're moving, in blocks per second", 2, 52); }

    @Override public Theme.Icon icon() { return Theme.Icon.MOVE; }

    @Override String label() { return "Speed"; }

    @Override String template() { return String.format("%." + decimals.i() + "f", 100.0) + unitText(); }

    @Override String value(boolean p) {
        if (p) return String.format("%." + decimals.i() + "f", 5.61 * factor()) + unitText();
        var pl = Minecraft.getInstance().player;
        if (pl == null) return null;
        long t = pl.tickCount;
        if (t != lastTick) {
            double dx = pl.getX() - lastX, dy = vertical.on() ? pl.getY() - lastY : 0, dz = pl.getZ() - lastZ;
            double now = lastTick < 0 || t - lastTick > 5 ? 0 : Math.sqrt(dx * dx + dy * dy + dz * dz) * 20 / (t - lastTick);
            speed = speed * 0.5 + now * 0.5; // a little smoothing so it doesn't flicker
            lastX = pl.getX();
            lastY = pl.getY();
            lastZ = pl.getZ();
            lastTick = t;
        }
        return String.format("%." + decimals.i() + "f", speed * factor()) + unitText();
    }
}
