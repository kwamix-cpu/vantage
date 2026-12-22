package vantage.hud;

import net.minecraft.client.gui.Font;
import vantage.combat.HitQuality;
import vantage.config.BoolOption;
import vantage.config.IntOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

/** A pill under the crosshair for each hit: reach and hit tier, in the tier's colour. */
public final class HitIndicator extends HudModule {
    final BoolOption showReach = own(new BoolOption("hud.hit.reach", "Show reach", "The distance of the hit", true));
    final BoolOption showTier = own(new BoolOption("hud.hit.tier", "Show hit tier", "3-BLOCK CRIT, SPRINT, ...", true));
    final IntOption duration = own(new IntOption("hud.hit.duration", "Shown for", "How long the pill stays after a hit", 1200, 300, 5000, 100, v -> String.format("%.1f s", v / 1000.0)));
    final BoolOption bar = own(new BoolOption("hud.hit.bar", "Colour bar", "A strip in the tier colour on the left", true));
    // 1.3.13
    final BoolOption fadeOut = own(new BoolOption("hud.hit.fade", "Fade out", "Fade away at the end instead of vanishing", true));
    final BoolOption tierColours = own(new BoolOption("hud.hit.tierColours", "Tier colours", "Colour the text by how good the hit was (off: the element's colour)", true));
    final vantage.config.IntOption decimals = own(new vantage.config.IntOption("hud.hit.decimals", "Reach decimals", "How exact the reach is", 2, 0, 3, 1, String::valueOf));
    final BoolOption blocks = own(new BoolOption("hud.hit.blocks", "\"blocks\" after reach", "Write the unit, like 2.97 blocks", false));
    final BoolOption lowercase = own(new BoolOption("hud.hit.lower", "Lowercase tier", "Write the tier as \"3-block crit\" instead of capitals", false));

    // 1.3.14
    final vantage.config.ChoiceOption best = own(new vantage.config.ChoiceOption("hud.hit.which", "Hits shown", "Which hits it appears for", 0, "Every hit", "Sprint hits and better", "Crits and 3-blocks", "Only 3-blocks"));
    final vantage.config.ChoiceOption separator = own(new vantage.config.ChoiceOption("hud.hit.separator", "Between reach and tier", "What goes between them", 0, "Space", "·", "|", "-"));
    final vantage.config.ChoiceOption order = own(new vantage.config.ChoiceOption("hud.hit.order", "Order", "Which comes first", 0, "Reach first", "Tier first"));
    final vantage.config.BoolOption pop = own(new vantage.config.BoolOption("hud.hit.pop", "Pop", "It grows for a moment on each hit", false));
    final vantage.config.ChoiceOption barSide = own(new vantage.config.ChoiceOption("hud.hit.barSide", "Bar place", "Where the colour bar is", 0, "Left", "Bottom", "Top"));

    HitIndicator() {
        super("hit", "Hit indicator", "Reach and hit quality of every hit, under the crosshair", true, 4, 0, 28, true, 0);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.SWORD; }

    private final vantage.ui.Fmt fmt = new vantage.ui.Fmt(), sampleFmt = new vantage.ui.Fmt();

    private String label(HitQuality q, double reach) {
        // the sample (for the width) and the live hit each keep their own, so neither pushes the other out
        String r = (q == HitQuality.THREE_BLOCK_SPRINT && reach == 2.97 ? sampleFmt : fmt).of("%." + decimals.i() + "f" + (blocks.on() ? " blocks" : ""), reach);
        String t = lowercase.on() ? q.label.toLowerCase(java.util.Locale.ROOT) : q.label;
        boolean sr = showReach.on() || !showTier.on();
        if (sr && showTier.on()) {
            String s = separator.i() == 0 ? "  " : " " + separator.text() + " ";
            return order.i() == 0 ? r + s + t : t + s + r;
        }
        return sr ? r : t;
    }

    @Override public int width(Font f) { return Theme.width(f, label(HitQuality.THREE_BLOCK_SPRINT, 2.97)) + 12; }

    @Override public int height(Font f) { return 13; }

    @Override public boolean active() {
        long age = System.currentTimeMillis() - HudEvents.lastHitAt;
        return HudEvents.lastTier != null && wanted(HudEvents.lastTier) && age >= 0 && age <= duration.i();
    }

    private boolean wanted(HitQuality q) {
        return switch (best.i()) {
            case 1 -> q.ordinal() <= HitQuality.SPRINT.ordinal();
            case 2 -> q.ordinal() <= HitQuality.CRIT.ordinal();
            case 3 -> q.threeBlock();
            default -> true;
        };
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        HitQuality q = p ? HitQuality.THREE_BLOCK_CRIT : HudEvents.lastTier;
        double reach = p ? 2.97 : HudEvents.lastReach;
        if (q == null) return;
        float a = 1f;
        if (!p) {
            long age = System.currentTimeMillis() - HudEvents.lastHitAt, total = duration.i(), fadeFrom = total * 2 / 3;
            if (fadeOut.on() && age > fadeFrom) a = 1f - (age - fadeFrom) / (float) Math.max(1, total - fadeFrom);
            if (a <= 0.02f) return;
        }
        String s = label(q, reach);
        int w = width(f), tw = Theme.width(f, s) + 12, x = (w - tw) / 2;
        float grow = pop.on() && !p ? 1f + 0.2f * Math.max(0f, 1f - (System.currentTimeMillis() - HudEvents.lastHitAt) / 140f) : 1f;
        g.push();
        g.translate(w / 2f, 6.5f);
        g.scale(grow, grow);
        g.translate(-w / 2f, -6.5f);
        if (background.on()) {
            Theme.box(g, x, 0, tw, 13, Theme.fade(slab(), a));
            shine(g, x, 0, tw, 13, a * opacity.i() / 100f);
            if (border.on()) Theme.frame(g, x, 0, tw, 13, 0, Theme.fade(borderColor.argb(), a));
        }
        int barCol = Theme.fade(q.color(), a);
        if (bar.on()) switch (barSide.i()) {
            case 1 -> Theme.boxPart(g, x, 0, tw, 13, barCol, x, 12, x + tw, 13);
            case 2 -> Theme.topEdge(g, x, 0, tw, 13, 1, barCol);
            default -> Theme.leftEdge(g, x, 0, tw, 13, 2, barCol);
        }
        text(g, f, s, x + 7, 3, Theme.fade(tierColours.on() ? q.color() : highlight(), a));
        g.pop();
    }
}
