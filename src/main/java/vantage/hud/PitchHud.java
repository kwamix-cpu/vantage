package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.ColorOption;
import vantage.config.IntOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

/**
 * Aim HUD (1.3.13, from KwamiX's AimHud mod): your pitch, the up/down angle you look at, under the crosshair.
 * Looking up is negative, like the game's F3. It turns green near a level aim. Display only: it never
 * touches your aim or input.
 */
public final class PitchHud extends HudModule {
    final IntOption decimals = own(new IntOption("hud.pitch.decimals", "Decimals", "How exact the angle is", 2, 0, 3, 1, v -> v == 0 ? "Whole degrees" : v + (v == 1 ? " decimal" : " decimals")));
    final IntOption nearZero = own(new IntOption("hud.pitch.near", "Level within", "The angle turns the level colour while it's this close to 0", 10, 1, 100, 1,
            v -> String.format("%.1f\u00b0", v / 10f)));
    final ColorOption levelColor = own(new ColorOption("hud.pitch.levelColor", "Level colour", "The colour while your aim is level", 0xFF55FF55, false));
    final BoolOption degreeSign = own(new BoolOption("hud.pitch.degree", "Degree sign", "Write \u00b0 after the number", true));
    final BoolOption upPositive = own(new BoolOption("hud.pitch.up", "Up is positive", "Count looking up as positive (the game counts it as negative)", false));
    final BoolOption showYaw = own(new BoolOption("hud.pitch.yaw", "Show yaw too", "Also show which way you face, left and right, in degrees", false));
    final ChoiceOption labelStyle = own(new ChoiceOption("hud.pitch.label", "Label", "A word in front of the angle", 0, "None", "Pitch", "P / Y"));
    final BoolOption arrow = own(new BoolOption("hud.pitch.arrow", "Up / down arrow", "A small arrow that shows if you look up or down", false));

    PitchHud() {
        super("pitch", "Aim HUD", "Your pitch (up/down aim angle) under the crosshair, green when level", false, 4, 0, 14, false, 0xFFFFFFFF);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.CROSSHAIR; }

    private final vantage.ui.Fmt pf = new vantage.ui.Fmt(), yf = new vantage.ui.Fmt();

    private String num(vantage.ui.Fmt fmt, float v) {
        return fmt.of("%." + decimals.i() + "f" + (degreeSign.on() ? "\u00b0" : ""), v);
    }

    private String text(float pitch, float yaw) {
        if (upPositive.on()) pitch = -pitch;
        String lab = switch (labelStyle.i()) {
            case 1 -> "Pitch ";
            case 2 -> "P ";
            default -> "";
        };
        String s = (arrow.on() ? (Math.abs(pitch) < 0.005f ? "\u2022 " : (pitch < 0) != upPositive.on() ? "\u25b2 " : "\u25bc ") : "") + lab + num(pf, pitch);
        if (showYaw.on()) s += (labelStyle.i() == 2 ? "  Y " : labelStyle.i() == 1 ? "  Yaw " : "  ") + num(yf, net.minecraft.util.Mth.wrapDegrees(yaw));
        return s;
    }

    @Override public int width(Font f) { return Theme.width(f, text(-88.888f, -179.999f)) + (background.on() ? 10 : 2); }

    @Override public int height(Font f) { return background.on() ? 14 : 10; }

    @Override public boolean active() { return Minecraft.getInstance().player != null; }

    @Override public void draw(Gfx g, Font f, boolean p) {
        var pl = Minecraft.getInstance().player;
        float pitch = p || pl == null ? 0.42f : pl.getXRot(), yaw = p || pl == null ? 37.5f : pl.getYRot();
        String s = text(pitch, yaw);
        int w = width(f), tw = Theme.width(f, s);
        panel(g, w, height(f), false);
        int col = Math.abs(pitch) < nearZero.i() / 10f ? levelColor.argb() : highlight();
        text(g, f, s, (w - tw) / 2, background.on() ? 3 : 1, col);
    }
}
