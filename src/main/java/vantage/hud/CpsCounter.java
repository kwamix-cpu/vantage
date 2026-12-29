package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import vantage.combat.FightTracker;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.IntOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

/** Attack clicks per second, and (1.3.13) right clicks too if you like. */
public final class CpsCounter extends HudModule {
    final BoolOption onlyFights = own(new BoolOption("hud.cps.fights", "Only during fights", "Hide when you're not fighting", false));
    // 1.3.13
    final ChoiceOption buttons = own(new ChoiceOption("hud.cps.buttons", "Clicks counted", "Which mouse buttons to count", 0, "Left", "Left and right", "Right"));
    final ChoiceOption format = own(new ChoiceOption("hud.cps.format", "Format", "How it's written", 0, "CPS 9", "9 CPS", "9"));
    final BoolOption colourBy = own(new BoolOption("hud.cps.colourBy", "Colour by speed", "Yellow from the high mark, red above the limit you set", false));
    final IntOption high = own(new IntOption("hud.cps.high", "High from", "Clicks a second that count as fast", 12, 4, 30, 1, v -> v + " CPS"));
    final IntOption limit = own(new IntOption("hud.cps.limit", "Limit", "Clicks a second some servers kick for (red at or above it)", 20, 5, 40, 1, v -> v + " CPS"));
    final BoolOption peak = own(new BoolOption("hud.cps.peak", "Best CPS", "Also show your highest CPS this session", false));

    // 1.3.14
    final vantage.config.ChoiceOption word = own(new vantage.config.ChoiceOption("hud.cps.labelText", "Label text", "The word next to the number", 0, "CPS", "cps", "Clicks"));
    final vantage.config.ChoiceOption separator = own(new vantage.config.ChoiceOption("hud.cps.separator", "Between left and right", "What goes between the two numbers", 0, "|", "/", "-", ":"));
    final vantage.config.IntOption hideIdle = own(new vantage.config.IntOption("hud.cps.hideIdle", "Hide after", "Time without clicking before it hides", 0, 0, 30, 1, v -> v == 0 ? "Never" : v + " s"));
    final vantage.config.BoolOption average = own(new vantage.config.BoolOption("hud.cps.average", "Average", "Also show your average while clicking", false));

    CpsCounter() {
        super("cps", "CPS counter", "How many times you clicked to attack in the last second", false, 0, 6, 138, true, 0);
        textLook();
        textPlace();
    }

    @Override public Theme.Icon icon() { return Theme.Icon.MOUSE; }

    private final java.util.ArrayDeque<Long> useClicks = new java.util.ArrayDeque<>();
    private boolean useWasDown;
    private int best;
    private double avg;
    private long clickedAt, sampledAt;
    private final vantage.ui.Fmt avgFmt = new vantage.ui.Fmt();

    private void idle(int l, int r) {
        long now = System.currentTimeMillis();
        int c = buttons.i() == 2 ? r : buttons.i() == 1 ? Math.max(l, r) : l;
        if (c == 0) return;
        clickedAt = now;
        if (now - sampledAt < 200) return;
        sampledAt = now;
        avg = avg == 0 ? c : avg * 0.95 + c * 0.05;
    }

    /** Right clicks in the last second, polled while drawn (only attack clicks are counted elsewhere). */
    private int rightCps() {
        boolean d;
        try {
            d = Minecraft.getInstance().options.keyUse.isDown();
        } catch (Throwable t) {
            d = false;
        }
        long now = System.currentTimeMillis();
        if (d && !useWasDown) useClicks.add(now);
        useWasDown = d;
        while (!useClicks.isEmpty() && useClicks.peekFirst() < now - 1000) useClicks.pollFirst();
        return useClicks.size();
    }

    private String value(int l, int r) { return value(l, r, best, average.on() ? avgFmt.of("%.1f", avg) : ""); }

    private String value(int l, int r, int best, String avg) {
        String v = switch (buttons.i()) {
            case 1 -> l + " " + separator.text() + " " + r;
            case 2 -> String.valueOf(r);
            default -> String.valueOf(l);
        };
        if (peak.on()) v += " (" + best + ")";
        if (average.on()) v += " avg " + avg;
        return v;
    }

    private String before() { return format.i() == 0 ? word.text() + " " : ""; }

    private String after() { return format.i() == 1 ? " " + word.text() : ""; }

    @Override public int width(Font f) {
        boolean p = inMenu();
        int l = p ? 9 : HudEvents.cps(), r = p ? 3 : rightCps();
        return keysWide(Theme.width(f, before()) + Theme.width(f, value(Steady.eights(l, 2), Steady.eights(r, 2), Steady.eights(best, 2), "88.8")) + Theme.width(f, after()) + bracketsWidth(f), 0);
    }

    @Override public int height(Font f) { return 14; }

    @Override public boolean active() {
        if (onlyFights.on() && !FightTracker.active()) return false;
        if (hideIdle.i() == 0) return true;
        idle(HudEvents.cps(), rightCps());
        return System.currentTimeMillis() - clickedAt < hideIdle.i() * 1000L;
    }

    private int colourFor(int cps) {
        if (!colourBy.on()) return highlight();
        return cps >= limit.i() ? Theme.BAD : cps >= high.i() ? Theme.WARN : highlight();
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        int l = p ? 9 : HudEvents.cps(), r = p ? 3 : rightCps();
        if (!p) idle(l, r);
        if (!p) best = Math.max(best, Math.max(l, buttons.i() == 0 ? 0 : r));
        int w = width(f);
        panel(g, w, 14, false);
        String v = value(l, r);
        int col = colourFor(buttons.i() == 2 ? r : l), words = wordCol(col);
        int x = piece(g, f, open(), startLine(g, w, Theme.width(f, before()) + Theme.width(f, v) + Theme.width(f, after()) + bracketsWidth(f)), 3, col);
        x = piece(g, f, before(), x, 3, words);
        x = piece(g, f, v, x, 3, col);
        x = piece(g, f, after(), x, 3, words);
        piece(g, f, close(), x, 3, col);
        g.pop();
    }
}
