package vantage.hud;

import net.minecraft.client.gui.Font;
import vantage.combat.FightTracker;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.ColorOption;
import vantage.config.IntOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

/** Your current combo next to the crosshair. */
public final class ComboCounter extends HudModule {
    final BoolOption label = own(new BoolOption("hud.combo.label", "\"COMBO\" label", "Small text under the number", true));
    final IntOption min = own(new IntOption("hud.combo.min", "Show from", "Smallest combo that appears", 2, 1, 6, 1, v -> v + (v == 1 ? " hit" : " hits")));
    // 1.3.13
    final ChoiceOption word = own(new ChoiceOption("hud.combo.labelText", "Label text", "The word under or beside the number", 0, "COMBO", "HITS", "x", "Combo"));
    final ChoiceOption layout = own(new ChoiceOption("hud.combo.layout", "Layout", "The label under the number, or on one line", 0, "Stacked", "One line"));
    final BoolOption best = own(new BoolOption("hud.combo.best", "Best combo", "Also show your best combo this fight", false));
    final BoolOption colourBySize = own(new BoolOption("hud.combo.colourBy", "Colour by size", "The number warms up as your combo grows: your colour, then orange, then red", false));
    final ColorOption bigColor = own(new ColorOption("hud.combo.bigColor", "Big combo colour", "The colour from 8 hits up, with Colour by size on", 0xFFFF5A5F, false));
    final BoolOption pop = own(new BoolOption("hud.combo.pop", "Pop on hit", "The number grows for a moment each time it goes up", true));
    final BoolOption bigNumber = own(new BoolOption("hud.combo.big", "Large number", "Draw the number twice as big", false));

    // 1.3.14
    final vantage.config.IntOption midFrom = own(new vantage.config.IntOption("hud.combo.midFrom", "Warm from", "Hits before the colour starts to change", 5, 2, 15, 1, v -> v + " hits"));
    final vantage.config.IntOption bigFrom = own(new vantage.config.IntOption("hud.combo.bigFrom", "Big from", "Hits before the big combo colour", 8, 3, 30, 1, v -> v + " hits"));
    final vantage.config.ChoiceOption prefix = own(new vantage.config.ChoiceOption("hud.combo.prefix", "Around the number", "What goes next to the number", 0, "None", "x7", "7x", "+7"));
    final vantage.config.IntOption popSize = own(new vantage.config.IntOption("hud.combo.popSize", "Pop size", "How much the number grows on a hit", 25, 5, 100, 5, v -> v + "%"));

    ComboCounter() {
        super("combo", "Combo counter", "Your combo, beside the crosshair", true, 4, 43, 0, false, 0xFFFFD43B);
        textLook();
    }

    @Override public Theme.Icon icon() { return Theme.Icon.FLAME; }

    private String wordText() { return word.text(); }

    private float numScale() { return bigNumber.on() ? 2f : 1f; }

    private String number(int c, int b) { String n = switch (prefix.i()) { case 1 -> "x" + c; case 2 -> c + "x"; case 3 -> "+" + c; default -> String.valueOf(c); };
        return open() + n + (best.on() ? " / " + b : "") + close(); }

    @Override public int width(Font f) {
        int nw = Math.round(Theme.width(f, number(99, 99)) * numScale());
        int own = !label.on() ? nw + 4 : layout.i() == 1 ? nw + 4 + Theme.width(f, wordText()) : Math.max(Theme.width(f, wordText()), nw) + 4;
        return panelled() ? Math.max(own, keysWide(0, 0)) : own;
    }

    @Override public int height(Font f) {
        int nh = Math.round(9 * numScale()) + 2;
        return label.on() && layout.i() == 0 ? nh + 9 : nh;
    }

    @Override public boolean active() {
        return FightTracker.comboLive() && FightTracker.combo >= min.i();
    }

    private int lastCombo;
    private long poppedAt;

    private int colourFor(int c) {
        if (!colourBySize.on()) return highlight();
        if (c >= bigFrom.i()) return bigColor.argb();
        if (c >= midFrom.i()) return Theme.mix(highlight(), bigColor.argb(), 0.5f);
        return highlight();
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        int c = p ? 7 : FightTracker.combo, b = p ? 9 : Math.max(FightTracker.bestCombo, c);
        long now = System.currentTimeMillis();
        if (!p && c > lastCombo) poppedAt = now;
        if (!p) lastCombo = c;
        int w = width(f), h = height(f);
        panel(g, w, h, false);
        String n = number(c, b);
        float s = numScale();
        float age = (now - poppedAt) / 150f;
        if (pop.on() && !p && age < 1f) s *= 1f + popSize.i() / 100f * (1f - age);
        boolean oneLine = label.on() && layout.i() == 1;
        int nw = Math.round(Theme.width(f, n) * s);
        int still = Math.round(Theme.width(f, n) * numScale());   // without the pop, so the label doesn't move
        int start = oneLine ? Math.max(2, (w - still - 2 - Theme.width(f, wordText())) / 2) : 0;
        int nx = oneLine ? start + (still - nw) / 2 : (w - nw) / 2;
        g.push();
        g.translate(nx + nw / 2f, 2 + 4.5f * numScale());
        g.scale(s, s);
        text(g, f, n, -Theme.width(f, n) / 2, -4, colourFor(c));
        g.pop();
        if (!label.on()) return;
        if (oneLine) text(g, f, wordText(), start + still + 2, Math.round(2 + 4.5f * numScale()) - 4, dimWordCol(colourFor(c)));
        else centered(g, f, wordText(), w / 2, Math.round(9 * numScale()) + 2, dimWordCol(colourFor(c)));
    }
}
