package vantage.hud;

import net.minecraft.client.gui.Font;
import vantage.combat.FightTracker;
import vantage.combat.HitQuality;
import vantage.combat.RangeTime;
import vantage.compat.Gfx;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.ColorOption;
import vantage.config.IntOption;
import vantage.ui.Fmt;
import vantage.ui.Theme;

/**
 * Your last hit: how far it was and how good. A pill under the crosshair for each hit, or a panel that stays in a corner
 * (Reach display until 1.3.14-beta.11, when the two became one).
 */
public final class HitIndicator extends HudModule {
    private static final int BY_TIER = 0, BY_REACH = 1;

    final ChoiceOption style = own(new ChoiceOption("hud.hit.style", "Style", "One line that pops up, or a panel with a line for each thing", 0, "Pill", "Panel"));
    final BoolOption showReach = own(new BoolOption("hud.hit.reach", "Reach", "The distance of the hit", true));
    final BoolOption showTier = own(new BoolOption("hud.hit.tier", "Hit tier", "3-BLOCK CRIT, SPRINT, ...", true));
    final BoolOption time = own(new BoolOption("hud.hit.time", "Hit time", "How many ms after they came into range you hit them. Only the first hit each time they come into range has one", true));
    final BoolOption average = own(new BoolOption("hud.hit.average", "Average reach", "Your average reach this fight", false));
    final BoolOption longest = own(new BoolOption("hud.hit.longest", "Longest reach", "Your longest reach this fight", false));

    { group("When and how long"); }
    final ChoiceOption which = own(new ChoiceOption("hud.hit.which", "Hits shown", "Which hits it appears for", 0, "Every hit", "Sprint hits and better", "Crits and 3-blocks", "Only 3-blocks"));
    final BoolOption real = own(new BoolOption("hud.hit.confirmed", "In step with the hit", "Shows when the hit counts, together with the red flash and the sound. Off: the moment you click, also for hits that don't count", true));
    final BoolOption stay = own(new BoolOption("hud.hit.stay", "Stay until the next hit", "Never hides on its own", false));
    final IntOption duration = own(new IntOption("hud.hit.duration", "Shown for", "How long it stays after a hit", 1200, 300, 30000, 100, v -> String.format("%.1f s", v / 1000.0)), () -> !stay.on());
    final BoolOption fadeOut = own(new BoolOption("hud.hit.fade", "Fade out", "Fade away at the end instead of vanishing", true), () -> !stay.on());
    final BoolOption pop = own(new BoolOption("hud.hit.pop", "Pop", "It grows for a moment on each hit", false));

    { group("Text"); }
    final IntOption decimals = own(new IntOption("hud.hit.decimals", "Reach decimals", "How exact the reach is", 2, 0, 3, 1, String::valueOf));
    final BoolOption blocks = own(new BoolOption("hud.hit.blocks", "\"blocks\" after reach", "Write the unit, like 2.97 blocks", false), () -> showReach.on());
    final BoolOption label = own(new BoolOption("hud.hit.label", "Labels", "The words Reach, Hit, Time, Average and Longest", true), this::panelStyle);
    final BoolOption lowercase = own(new BoolOption("hud.hit.lower", "Lowercase tier", "Write the tier as \"3-block crit\" instead of capitals", false), () -> showTier.on());
    final ChoiceOption order = own(new ChoiceOption("hud.hit.order", "Order", "Which comes first", 0, "Reach first", "Tier first"), () -> showReach.on() && showTier.on());
    final ChoiceOption separator = own(new ChoiceOption("hud.hit.separator", "Between them", "What goes between reach and tier", 0, "Space", "·", "|", "-"), () -> !panelStyle());

    { group("Colours"); }
    final ChoiceOption colour = own(new ChoiceOption("hud.hit.colour", "Colour by", "What the colour tells you", BY_TIER, "How good the hit was", "How far it was", "Highlight colour"));
    final IntOption far = own(new IntOption("hud.hit.far", "Far from", "Hits from this far count as far", 28, 20, 35, 1, v -> String.format("%.1f blocks", v / 10.0)), this::byReach);
    final ColorOption farColor = own(new ColorOption("hud.hit.farColor", "Far colour", "Hits from far away", Theme.GOOD, false), this::byReach);
    final IntOption close = own(new IntOption("hud.hit.close", "Close under", "Hits nearer than this count as close", 20, 5, 30, 1, v -> String.format("%.1f blocks", v / 10.0)), this::byReach);
    final ColorOption closeColor = own(new ColorOption("hud.hit.closeColor", "Close colour", "Hits from up close", Theme.WARN, false), this::byReach);

    HitIndicator() {
        super("hit", "Hit indicator", "The reach, quality and timing of your hits", true, 4, 0, 66, true, 0);
        textLook();
    }

    @Override public Theme.Icon icon() { return Theme.Icon.SWORD; }

    private boolean panelStyle() { return style.i() == 1; }

    private boolean byReach() { return colour.i() == BY_REACH; }

    // ------------------------------------------------------------------ the hit it shows

    /** The last hit that "Hits shown" lets through. */
    private HitQuality tier;
    private double reach;
    private int ms = RangeTime.NONE;
    private long at;
    /** Your average and longest reach as they were when it showed that hit. */
    private double avgThen, maxThen;

    private void follow() {
        boolean r = real.on();
        HitQuality q = r ? HudEvents.realTier : HudEvents.lastTier;
        long when = r ? HudEvents.realHitAt : HudEvents.lastHitAt;
        if (q == null || when == at || !wanted(q)) return;
        tier = q;
        reach = r ? HudEvents.realReach : HudEvents.lastReach;
        ms = r ? HudEvents.realMs : HudEvents.lastMs;
        at = when;
        avgThen = FightTracker.reachAvg();
        maxThen = FightTracker.reachMax;
    }

    /** Whether hits have to be timed for this. */
    public boolean timed() { return enabled.on() && time.on(); }

    private boolean wanted(HitQuality q) {
        return switch (which.i()) {
            case 1 -> q.ordinal() <= HitQuality.SPRINT.ordinal();
            case 2 -> q.ordinal() <= HitQuality.CRIT.ordinal();
            case 3 -> q.threeBlock();
            default -> true;
        };
    }

    @Override public boolean active() {
        follow();
        if (stay.on()) return tier != null || panelStyle();
        long age = System.currentTimeMillis() - at;
        return tier != null && age >= 0 && age <= duration.i();
    }

    private int color(HitQuality q, double r) {
        if (colour.i() == BY_TIER) return q == null ? highlight() : q.color();
        if (colour.i() == BY_REACH && q != null) {
            if (r * 10 >= far.i()) return farColor.argb();
            if (r * 10 < close.i()) return closeColor.argb();
        }
        return highlight();
    }

    // ------------------------------------------------------------------ the words

    private final Fmt fmt = new Fmt(), sampleFmt = new Fmt(), avgFmt = new Fmt(), maxFmt = new Fmt();

    private String blocks(Fmt with, double r, boolean unit) { return with.of("%." + decimals.i() + "f" + (unit ? " blocks" : ""), r); }

    private String tierName(HitQuality q) { return lowercase.on() ? q.label.toLowerCase(java.util.Locale.ROOT) : q.label; }

    /** With nothing chosen it still says how far the hit was. */
    private boolean reachShown() { return showReach.on() || !showTier.on() && !time.on() && !average.on() && !longest.on(); }

    private double avg(boolean p) { return p ? 2.71 : FightTracker.hits == 0 ? 0 : avgThen; }

    private double max(boolean p) { return p ? 3.00 : FightTracker.hits == 0 ? 0 : maxThen; }

    /** The pill's text. The sample (for the width) and the live hit each keep their own, so neither pushes the other out. */
    private String line(HitQuality q, double r, int ms, boolean p, Fmt with) {
        String sep = separator.i() == 0 ? "  " : " " + separator.text() + " ";
        String dist = reachShown() ? blocks(with, r, blocks.on()) : null, name = showTier.on() ? tierName(q) : null;
        String first = order.i() == 0 ? dist : name, second = order.i() == 0 ? name : dist;
        String s = first == null ? second : second == null ? first : first + sep + second;
        if (time.on() && ms != RangeTime.NONE) s = (s == null ? "" : s + sep) + ms + " ms";
        if (average.on()) s = (s == null ? "" : s + sep) + "avg " + blocks(avgFmt, avg(p), false);
        if (longest.on()) s = (s == null ? "" : s + sep) + "max " + blocks(maxFmt, max(p), false);
        return s == null ? "-" : s;   // only the hit time is on, and this hit has none
    }

    private int rows() { return (reachShown() ? 1 : 0) + (showTier.on() ? 1 : 0) + (time.on() ? 1 : 0) + (average.on() ? 1 : 0) + (longest.on() ? 1 : 0); }

    // ------------------------------------------------------------------ drawing

    @Override public int width(Font f) {
        if (panelStyle()) return keysWide(rowsWidth(f), 0);
        int tw = Theme.width(f, line(HitQuality.THREE_BLOCK_SPRINT, 2.97, 1888, true, sampleFmt)) + bracketsWidth(f);
        return background.on() ? keysWide(tw, 0) : tw + 12;
    }

    /** How wide the panel's lines are. */
    private int rowsWidth(Font f) {
        int w = 0;
        String number = blocks(sampleFmt, 2.97, false), withUnit = blocks.on() ? number + " blocks" : number;
        if (reachShown()) w = Math.max(w, rowWidth(f, "Reach", withUnit));
        if (showTier.on()) w = Math.max(w, rowWidth(f, "Hit", tierName(HitQuality.THREE_BLOCK_SPRINT)));
        if (time.on()) w = Math.max(w, rowWidth(f, "Time", "1888 ms"));
        if (average.on()) w = Math.max(w, rowWidth(f, "Average", number));
        if (longest.on()) w = Math.max(w, rowWidth(f, "Longest", number));
        return w;
    }

    private int rowWidth(Font f, String word, String value) { return (label.on() ? Theme.width(f, word) + 8 : 0) + Theme.width(f, value); }

    @Override public int height(Font f) { return panelStyle() ? 3 + rows() * 11 : 13; }

    @Override public void draw(Gfx g, Font f, boolean p) {
        HitQuality q = p ? HitQuality.THREE_BLOCK_CRIT : tier;
        double r = p ? 2.97 : reach;
        if (q == null && !panelStyle()) return;
        long age = System.currentTimeMillis() - at;
        float a = 1f;
        if (!p && !stay.on()) {
            long total = duration.i(), fadeFrom = Math.max(total * 2 / 3, total - 1500);
            if (fadeOut.on() && age > fadeFrom) a = 1f - (age - fadeFrom) / (float) Math.max(1, total - fadeFrom);
            if (a <= 0.02f) return;
        }
        int w = width(f), h = height(f);
        float grow = pop.on() && !p ? 1f + 0.2f * Math.max(0f, 1f - age / 140f) : 1f;
        g.push();
        g.translate(w / 2f, h / 2f);
        g.scale(grow, grow);
        g.translate(-w / 2f, -h / 2f);
        if (panelStyle()) drawPanel(g, f, w, h, q, r, a, p);
        else drawPill(g, f, w, q, r, a, p);
        g.pop();
    }

    private void drawPill(Gfx g, Font f, int w, HitQuality q, double r, float a, boolean p) {
        String s = open() + line(q, r, p ? 85 : ms, p, fmt) + close();
        int tw = Theme.width(f, s), col = Theme.fade(color(q, r), a);
        if (background.on()) {
            int px = padX(), py = padY(), bx = -px, bw = w + px * 2, bh = 13 + py * 2;
            Theme.box(g, bx, -py, bw, bh, Theme.fade(slab(), a));
            shine(g, bx, -py, bw, bh, a * opacity.i() / 100f);
            if (border.on()) Theme.frame(g, bx, -py, bw, bh, 0, Theme.fade(borderColor.argb(), a));
        }
        text(g, f, s, startLine(g, w, tw), 3, col);
        g.pop();
    }

    private void drawPanel(Gfx g, Font f, int w, int h, HitQuality q, double r, float a, boolean p) {
        fade = a;
        try {
            panel(g, w, h, false);
        } finally {
            fade = 1f;
        }
        // lines too long for the box are all drawn a little smaller, in the middle of it
        int full = Math.max(w, rowsWidth(f) + 6);
        float k = w / (float) full;
        g.push();
        g.translate(0, h / 2f * (1 - k));
        g.scale(k, k);
        w = full;
        int edge = Math.min(5, (w - rowsWidth(f)) / 2);
        int y = 3, col = Theme.fade(color(q, r), a);
        String dist = q == null ? "-" : blocks(fmt, r, blocks.on()), name = q == null ? "-" : tierName(q);
        for (int i = 0; i < 2; i++) {
            if (i == order.i()) { if (reachShown()) y = row(g, f, w, edge, y, "Reach", dist, col, a); }
            else if (showTier.on()) y = row(g, f, w, edge, y, "Hit", name, col, a);
        }
        int plain = Theme.fade(highlight(), a);
        if (time.on()) y = row(g, f, w, edge, y, "Time", p ? "85 ms" : q == null || ms == RangeTime.NONE ? "-" : ms + " ms", col, a);
        if (average.on()) y = row(g, f, w, edge, y, "Average", blocks(avgFmt, avg(p), false), plain, a);
        if (longest.on()) row(g, f, w, edge, y, "Longest", blocks(maxFmt, max(p), false), plain, a);
        g.pop();
    }

    private int row(Gfx g, Font f, int w, int edge, int y, String word, String value, int col, float a) {
        if (label.on()) text(g, f, word, edge, y, oneColour.on() ? col : Theme.fade(labelCol(), a));
        right(g, f, value, w - edge, y, col);
        return y + 11;
    }
}
