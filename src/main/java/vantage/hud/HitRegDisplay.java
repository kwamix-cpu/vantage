package vantage.hud;

import net.minecraft.client.gui.Font;
import vantage.combat.FightTracker;
import vantage.combat.HitReg;
import vantage.config.BoolOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

/** Hit registration: how many of your hits the server registered this session, and how fast. */
public final class HitRegDisplay extends HudModule {
    final BoolOption onlyFights = own(new BoolOption("hud.hitreg.fights", "Only during fights", "Hide when you're not fighting", true));
    final BoolOption delay = own(new BoolOption("hud.hitreg.delay", "Show delay", "Average time for the server to confirm a hit", true));

    // 1.3.14
    final vantage.config.BoolOption word = own(new vantage.config.BoolOption("hud.hitreg.label", "Label", "The word Reg in front", true));
    final vantage.config.ChoiceOption format = own(new vantage.config.ChoiceOption("hud.hitreg.format", "Format", "How it is written", 0, "90%", "18/20", "18/20 · 90%", "2 lost"));
    final vantage.config.ChoiceOption scope = own(new vantage.config.ChoiceOption("hud.hitreg.scope", "Count", "This session, or only the fight", 0, "This session", "This fight"));
    final vantage.config.BoolOption colourBy = own(new vantage.config.BoolOption("hud.hitreg.colourBy", "Colour by result", "Green, yellow or red by how many hits counted", true));
    final vantage.config.IntOption good = own(new vantage.config.IntOption("hud.hitreg.good", "Good from", "Share of hits that is green", 90, 50, 100, 5, v -> v + "%"));
    final vantage.config.IntOption bad = own(new vantage.config.IntOption("hud.hitreg.bad", "Bad below", "Share of hits that is red", 70, 10, 95, 5, v -> v + "%"));

    HitRegDisplay() {
        super("hitreg", "Hit registration", "Share of your hits the server accepted (Settings, Performance)", false, 0, 6, 156, true, 0);
        textLook(true);
        textPlace();
    }

    @Override public Theme.Icon icon() { return Theme.Icon.BOLT; }

    @Override public int width(Font f) { return (word.on() ? Theme.width(f, "Reg") + 8 : 2) + Theme.width(f, count(888, 888) + (delay.on() ? " · 999ms" : "")) + bracketsWidth(f) + 8; }

    private boolean fight() { return scope.i() == 1; }

    private String count(int ok, int tried) {
        return switch (format.i()) {
            case 1 -> ok + "/" + tried;
            case 2 -> ok + "/" + tried + " · " + Theme.pct(ok, tried);
            case 3 -> (tried - ok) + " lost";
            default -> Theme.pct(ok, tried);
        };
    }

    @Override public int height(Font f) { return 14; }

    @Override public boolean active() { return !onlyFights.on() || FightTracker.active(); }

    @Override public void draw(Gfx g, Font f, boolean p) {
        int ok = p ? 18 : fight() ? HitReg.ok : HitReg.sOk, tried = p ? 20 : fight() ? HitReg.ok + HitReg.fail : HitReg.sOk + HitReg.sFail,
                d = p ? 84 : fight() ? HitReg.delayAvg() : HitReg.sDelayAvg();
        int col = tried == 0 ? wordCol(highlight()) : !colourBy.on() ? highlight() : ok * 100 >= tried * good.i() ? Theme.GOOD : ok * 100 >= tried * bad.i() ? Theme.WARN : Theme.BAD;
        String v = count(ok, tried) + (delay.on() && d > 0 ? " · " + d + "ms" : "");
        int w = width(f);
        panel(g, w, 14, false);
        int lead = word.on() ? Theme.width(f, "Reg") + Theme.width(f, " ") : 0;
        int x = piece(g, f, open(), textX(w, lead + Theme.width(f, v) + bracketsWidth(f), 5), 3, col);
        if (word.on()) x = piece(g, f, "Reg", x, 3, wordCol(col)) + Theme.width(f, " ");
        x = piece(g, f, v, x, 3, col);
        piece(g, f, close(), x, 3, col);
    }
}
