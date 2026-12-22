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

    // 1.3.14
    final vantage.config.IntOption levelAt = own(new vantage.config.IntOption("hud.pitch.levelAt", "Level at", "The angle that counts as level, if yours is not 0", 0, -450, 450, 5, v -> String.format("%.1f°", v / 10f)));
    final vantage.config.BoolOption steep = own(new vantage.config.BoolOption("hud.pitch.steep", "Steep colour", "A second colour when you look far up or down", false));
    final vantage.config.IntOption steepFrom = own(new vantage.config.IntOption("hud.pitch.steepFrom", "Steep from", "How far from level counts as steep", 30, 5, 85, 5, v -> v + "°"));
    final vantage.config.ColorOption steepColor = own(new vantage.config.ColorOption("hud.pitch.steepColor", "Steep looks", "The colour while you look far up or down", 0xFFFF5A5F, false));
    final vantage.config.BoolOption ladder = own(new vantage.config.BoolOption("hud.pitch.bar", "Level bar", "A small bar that shows how far off level you are", false));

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

    @Override public int height(Font f) { return (background.on() ? 14 : 10) + (ladder.on() ? 4 : 0); }

    @Override public boolean active() { return Minecraft.getInstance().player != null; }

    @Override public void draw(Gfx g, Font f, boolean p) {
        var pl = Minecraft.getInstance().player;
        float pitch = p || pl == null ? 0.42f : pl.getXRot(), yaw = p || pl == null ? 37.5f : pl.getYRot();
        String s = text(pitch, yaw);
        int w = width(f), tw = Theme.width(f, s);
        panel(g, w, height(f), false);
        float off = pitch - levelAt.i() / 10f;
        int col = Math.abs(off) < nearZero.i() / 10f ? levelColor.argb() : steep.on() && Math.abs(off) >= steepFrom.i() ? steepColor.argb() : highlight();
        if (ladder.on()) {
            int by = background.on() ? 13 : 10, mid = w / 2, len = Math.round(Math.min(1f, Math.abs(off) / 90f) * (w / 2f - 4));
            g.fill(4, by, w - 4, by + 1, Theme.fade(labelCol(), 0.35f));
            g.fill(off < 0 ? mid - len : mid, by - 1, off < 0 ? mid + 1 : mid + len + 1, by + 2, col);
        }
        text(g, f, s, (w - tw) / 2, background.on() ? 3 : 1, col);
    }
}
