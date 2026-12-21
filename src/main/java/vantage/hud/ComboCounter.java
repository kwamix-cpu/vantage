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
    // 1.3.14
    final ChoiceOption word = own(new ChoiceOption("hud.combo.word", "Label text", "The word under or beside the number", 0, "COMBO", "HITS", "x", "Combo"));
    final ChoiceOption layout = own(new ChoiceOption("hud.combo.layout", "Layout", "The label under the number, or on one line", 0, "Stacked", "One line"));
    final BoolOption best = own(new BoolOption("hud.combo.best", "Best combo", "Also show your best combo this fight", false));
    final BoolOption colourBySize = own(new BoolOption("hud.combo.colourBy", "Colour by size", "The number warms up as your combo grows: your colour, then orange, then red", false));
    final ColorOption bigColor = own(new ColorOption("hud.combo.bigColor", "Big combo colour", "The colour from 8 hits up, with Colour by size on", 0xFFFF5A5F, false));
    final BoolOption pop = own(new BoolOption("hud.combo.pop", "Pop on hit", "The number grows for a moment each time it goes up", true));
    final BoolOption bigNumber = own(new BoolOption("hud.combo.big", "Large number", "Draw the number twice as big", false));

    ComboCounter() {
        super("combo", "Combo counter", "Your combo, beside the crosshair", true, 4, 30, -26, false, 0xFFFFD43B);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.BOLT; }

    private String wordText() { return word.text(); }

    private float numScale() { return bigNumber.on() ? 2f : 1f; }

    private String number(int c, int b) { return c + (best.on() ? " / " + b : ""); }

    @Override public int width(Font f) {
        int nw = Math.round(Theme.width(f, number(99, 99)) * numScale());
        if (!label.on()) return nw + 4;
        if (layout.i() == 1) return nw + 4 + Theme.width(f, wordText());
        return Math.max(Theme.width(f, wordText()), nw) + 4;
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
        if (c >= 8) return bigColor.argb();
        if (c >= 5) return Theme.mix(highlight(), bigColor.argb(), 0.5f);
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
        if (pop.on() && !p && age < 1f) s *= 1f + 0.25f * (1f - age);
        boolean oneLine = label.on() && layout.i() == 1;
        int nw = Math.round(Theme.width(f, n) * s);
        int nx = oneLine ? 2 : (w - nw) / 2;
        g.push();
        g.translate(nx + nw / 2f, 2 + 4.5f * numScale());
        g.scale(s, s);
        text(g, f, n, -Theme.width(f, n) / 2, -4, colourFor(c));
        g.pop();
        if (!label.on()) return;
        if (oneLine) text(g, f, wordText(), 2 + Math.round(Theme.width(f, number(99, 99)) * numScale()) + 2, Math.round(2 + 4.5f * numScale()) - 4, dimCol());
        else centered(g, f, wordText(), w / 2, Math.round(9 * numScale()) + 2, dimCol());
    }
}
