package vantage.hud;

import java.util.List;

/**
 * What a module dragged in the layout editor lines up with (1.3.14-beta.22): the middle of the screen, the middle of any
 * other module, and the edges of the ones near it. The closest line wins; when two are as close, a middle beats an edge.
 */
final class Snap {
    /** How near a line has to be, how near a module has to be for its edges to count, and the gap left between neighbours. */
    static final int REACH = 5, NEAR = 80, GAP = 3;

    /** Where the module goes, where the guide is drawn, and the module it lines up with (null for the screen). */
    record Hit(int pos, int line, HudModule.Box with) {}

    private final int start, size, screen;
    private Hit best;
    private int bestScore = Integer.MAX_VALUE;

    private Snap(int start, int size, int screen) {
        this.start = start;
        this.size = size;
        this.screen = screen;
    }

    /** Left and right. */
    static Hit across(HudModule.Box m, List<HudModule.Box> others, int width) {
        Snap s = new Snap(m.x(), m.w(), width);
        s.middle(0, width, 0, null);
        for (HudModule.Box o : others) s.module(o.x(), o.w(), gap(m.y(), m.h(), o.y(), o.h()), o);
        return s.best;
    }

    /** Up and down. */
    static Hit down(HudModule.Box m, List<HudModule.Box> others, int height) {
        Snap s = new Snap(m.y(), m.h(), height);
        s.middle(0, height, 0, null);
        for (HudModule.Box o : others) s.module(o.y(), o.h(), gap(m.x(), m.w(), o.x(), o.w()), o);
        return s.best;
    }

    /** The space between two spans; 0 or less when they overlap. */
    private static int gap(int a, int aSize, int b, int bSize) { return Math.max(b - (a + aSize), a - (b + bSize)); }

    private void middle(int o, int oSize, int away, HudModule.Box with) {
        offer(Math.floorDiv(2 * o + oSize - size, 2), o + oSize / 2, 0, away, with);
    }

    private void module(int o, int oSize, int away, HudModule.Box with) {
        middle(o, oSize, Math.max(0, away), with);
        if (away > NEAR) return;
        int end = o + oSize;
        offer(o, o, 1, away, with);
        offer(end - size, end - 1, 1, away, with);
        if (away >= 0) return;
        // side by side
        offer(end + GAP, end + 1, 1, 0, with);
        offer(o - GAP - size, o - 2, 1, 0, with);
    }

    private void offer(int pos, int line, int edge, int away, HudModule.Box with) {
        int off = Math.abs(pos - start);
        if (off >= REACH || pos < 0 || pos + size > screen) return;
        // the distance first, then a middle before an edge, then the nearest module
        int score = off * 100_000 + edge * 50_000 + Math.min(49_999, Math.max(0, away));
        if (score >= bestScore) return;
        bestScore = score;
        best = new Hit(pos, line, with);
    }
}
