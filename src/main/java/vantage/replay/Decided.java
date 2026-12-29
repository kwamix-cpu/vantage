package vantage.replay;

import vantage.data.FightRecord;
import vantage.ui.Theme;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What decided a fight (2.0.0): the longest runs of hits either side got in without one back, in plain words, and a few numbers
 * side by side. Only from what the fight recorded, so it says nothing when there was no run worth naming.
 */
public final class Decided {
    private Decided() {}

    /** One run: when it starts, whose it was and what to say about it. */
    public record Moment(int at, boolean yours, int hits, String text) {}

    /** One line of the comparison; {@code lead}: 1 you, -1 them, 0 even. */
    public record Row(String name, String you, String them, int lead) {}

    private static final int HIT = 0, TAKEN = 1, RESET = 3;

    /** The biggest runs of three hits or more, at most {@code most}, in the order they happened. */
    public static List<Moment> moments(FightRecord f, int most) {
        List<Moment> all = runs(f, 3);
        all.sort(Comparator.comparingInt((Moment m) -> -m.hits).thenComparingInt(Moment::at));
        List<Moment> out = new ArrayList<>(all.subList(0, Math.min(most, all.size())));
        out.sort(Comparator.comparingInt(Moment::at));
        return out;
    }

    private static List<Moment> runs(FightRecord f, int least) {
        List<Moment> out = new ArrayList<>();
        int n = f.et == null || f.ek == null ? 0 : Math.min(f.et.length, f.ek.length);
        int side = -1, hits = 0, from = 0, resetAt = -100_000;
        boolean reset = false;
        for (int i = 0; i <= n; i++) {
            int kind = i < n ? f.ek[i] : -1;
            if (i < n && kind == RESET) resetAt = f.et[i];
            if (i < n && kind != HIT && kind != TAKEN) continue;
            if (kind == side && i < n) { hits++; continue; }
            if (hits >= least) out.add(new Moment(from, side == HIT, hits, say(side == HIT, hits, reset)));
            if (i == n) break;
            side = kind;
            hits = 1;
            from = f.et[i];
            reset = kind == HIT && f.et[i] - resetAt <= 1500;
        }
        return out;
    }

    private static String say(boolean yours, int hits, boolean reset) {
        return yours ? "You hit them " + hits + " times in a row" + (reset ? " after a jump reset." : ".") : "They hit you " + hits + " times in a row.";
    }

    public static List<Row> rows(FightRecord f) {
        List<Row> out = new ArrayList<>();
        out.add(row("Hits", f.hitsDealt, f.taken));
        if (f.reachAvg > 0 && f.oppReachN > 0) out.add(new Row("Average reach", Theme.fixed(f.reachAvg, 2), Theme.fixed(f.oppReachAvg, 2), Math.abs(f.reachAvg - f.oppReachAvg) < 0.005 ? 0 : f.reachAvg > f.oppReachAvg ? 1 : -1));
        int you = 0, them = 0;
        for (Moment m : runs(f, 1)) if (m.yours) you = Math.max(you, m.hits); else them = Math.max(them, m.hits);
        if (you + them > 0) out.add(row("Longest run", you, them));
        return out;
    }

    private static Row row(String name, int you, int them) { return new Row(name, String.valueOf(you), String.valueOf(them), Integer.compare(you, them)); }
}
