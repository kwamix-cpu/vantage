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

    // 1.3.15
    final BoolOption reason = own(new BoolOption("hud.hitreg.reason", "Say why a hit didn't count", "Too early, Lag spike or Not taken, for a second", true));
    private static final String[] WHY = {"", "Too early", "Lag spike", "Not taken"};
    private static final long WHY_MS = 1000;

    /** Why your last hit didn't count, while that's shown (0: nothing to say). */
    private int why(boolean p) { return p || !reason.on() || System.currentTimeMillis() - HitReg.whyAt > WHY_MS ? 0 : HitReg.why; }

    HitRegDisplay() {
        super("hitreg", "Hit registration", "Share of your hits the server accepted (Settings, Performance)", false, 0, 6, 156, true, 0);
        textLook();
        textPlace();
    }

    @Override public Theme.Icon icon() { return Theme.Icon.BOLT; }

    private int ok(boolean p) { return p ? 18 : fight() ? HitReg.ok : HitReg.sOk; }

    private int tried(boolean p) { return p ? 20 : fight() ? HitReg.ok + HitReg.fail : HitReg.sOk + HitReg.sFail; }

    private String value(boolean p) {
        int d = p ? 84 : fight() ? HitReg.delayAvg() : HitReg.sDelayAvg();
        return count(ok(p), tried(p)) + (delay.on() && d > 0 ? " · " + d + "ms" : "");
    }

    /** How wide "Reg " is, when it's on. */
    private int lead(Font f) { return word.on() ? Theme.width(f, "Reg") + Theme.width(f, " ") : 0; }

    private int textWidth(Font f, boolean p) { return lead(f) + Theme.width(f, value(p)) + bracketsWidth(f); }

    @Override public int width(Font f) {
        boolean p = inMenu(), lost = format.i() == 3;
        String room = count(lost ? 0 : Steady.eights(ok(p), 3), lost ? Steady.eights(tried(p) - ok(p), 2) : Steady.eights(tried(p), 3)) + (delay.on() ? " · 888ms" : "");
        int w = Math.max(textWidth(f, p), lead(f) + Theme.width(f, room) + bracketsWidth(f));
        if (reason.on()) for (String s : WHY) w = Math.max(w, Theme.width(f, s) + bracketsWidth(f));   // so the box never grows for it
        return w + 10;
    }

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
        int ok = ok(p), tried = tried(p);
        int col = tried == 0 ? wordCol(highlight()) : !colourBy.on() ? highlight() : ok * 100 >= tried * good.i() ? Theme.GOOD : ok * 100 >= tried * bad.i() ? Theme.WARN : Theme.BAD;
        int why = why(p);
        String v = why > 0 ? WHY[why] : value(p);
        if (why > 0) col = !colourBy.on() ? highlight() : why == HitReg.WHY_EARLY ? Theme.WARN : Theme.BAD;
        int tw = why > 0 ? Theme.width(f, v) + bracketsWidth(f) : textWidth(f, p), w = Math.max(tw + 10, width(f));
        panel(g, w, 14, false);
        int x = piece(g, f, open(), textX(w, tw, 5), 3, col);
        if (word.on() && why == 0) x = piece(g, f, "Reg", x, 3, wordCol(col)) + Theme.width(f, " ");
        x = piece(g, f, v, x, 3, col);
        piece(g, f, close(), x, 3, col);
    }
}
