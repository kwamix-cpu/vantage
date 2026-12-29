package vantage.hud;

import net.minecraft.client.gui.Font;
import vantage.combat.FightTracker;
import vantage.config.ChoiceOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

/** A stoplight showing whether the opponent is coming at you (green), holding (yellow) or backing off (red). */
public final class DirectionLight extends HudModule {
    static final int GO = 0xFF4CD964, STOP = 0xFFE03131, WAIT = 0xFFFFD43B;
    final ChoiceOption style = own(new ChoiceOption("hud.direction.style", "Style", "Lights, a word, or both", 0, "Lights", "Word", "Both"));

    // 1.3.14
    final vantage.config.IntOption lightSize = own(new vantage.config.IntOption("hud.direction.size", "Light size", "How big each light is", 4, 3, 10, 1, v -> v + " px"));
    final vantage.config.IntOption gap = own(new vantage.config.IntOption("hud.direction.gap", "Light gap", "The space between the lights", 4, 1, 12, 1, v -> v + " px"));
    final vantage.config.BoolOption upright = own(new vantage.config.BoolOption("hud.direction.upright", "Upright", "Stack the lights like a real traffic light", false));
    final vantage.config.BoolOption onlyLit = own(new vantage.config.BoolOption("hud.direction.onlyLit", "Only the lit one", "Leave out the two that are off", false));
    final vantage.config.ColorOption go = own(new vantage.config.ColorOption("hud.direction.go", "Coming colour", "Your opponent is coming at you", GO, false));
    final vantage.config.ColorOption wait = own(new vantage.config.ColorOption("hud.direction.wait", "Holding colour", "Your opponent keeps their distance", WAIT, false));
    final vantage.config.ColorOption stop = own(new vantage.config.ColorOption("hud.direction.stop", "Backing off colour", "Your opponent is moving away", STOP, false));

    DirectionLight() {
        super("direction", "Direction light", "Whether your opponent is coming at you or backing off", true, 4, -44, 0, false, 0);
        own(vantage.config.Prefs.Combat.STOPLIGHT);
    }

    static String word(FightTracker.Direction d) {
        return d == FightTracker.Direction.FORWARD ? "COMING" : d == FightTracker.Direction.BACKWARD ? "BACKING OFF" : "HOLDING";
    }

    static int color(FightTracker.Direction d) {
        return d == FightTracker.Direction.FORWARD ? GO : d == FightTracker.Direction.BACKWARD ? STOP : WAIT;
    }

    @Override public Theme.Icon icon() { return Theme.Icon.COMPASS; }

    @Override public int width(Font f) { return Math.max(style.i() == 1 ? 0 : (upright.on() ? lightSize.i() : row()) + 2, style.i() == 0 ? 0 : Theme.width(f, "BACKING OFF") + 4); }

    @Override public int height(Font f) { return (style.i() == 1 ? 0 : (upright.on() ? row() : lightSize.i()) + 4) + (style.i() == 0 ? 0 : style.i() == 1 ? 10 : 11); }

    @Override public boolean active() { return FightTracker.active(); }

    @Override public void draw(Gfx g, Font f, boolean p) {
        FightTracker.Direction d = p ? FightTracker.Direction.FORWARD : FightTracker.direction;
        int w = width(f);
        panel(g, w, height(f), false);
        int y = 1;
        if (style.i() != 1) {
            int step = lightSize.i() + gap.i(), sx = upright.on() ? 0 : step, sy = upright.on() ? step : 0;
            int x = (w - (upright.on() ? lightSize.i() : row())) / 2;
            light(g, x, y + 1, stop.argb(), d == FightTracker.Direction.BACKWARD);
            light(g, x + sx, y + 1 + sy, wait.argb(), d == FightTracker.Direction.IDLE);
            light(g, x + sx * 2, y + 1 + sy * 2, go.argb(), d == FightTracker.Direction.FORWARD);
            y += (upright.on() ? row() : lightSize.i()) + 5;
        }
        if (style.i() != 0) centered(g, f, word(d), w / 2, y + (style.i() == 1 ? 1 : 0), d == FightTracker.Direction.FORWARD ? go.argb() : d == FightTracker.Direction.BACKWARD ? stop.argb() : wait.argb());
    }

    private int row() { return lightSize.i() * 3 + gap.i() * 2; }

    private void light(Gfx g, int x, int y, int color, boolean on) {
        if (!on && onlyLit.on()) return;
        int s = lightSize.i();
        Theme.box(g, x - 1, y - 1, s + 2, s + 2, 0x59000000);
        Theme.box(g, x, y, s, s, on ? color : Theme.fade(color, 0.25f));
    }
}
