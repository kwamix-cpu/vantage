package vantage.ui.pages;

import net.minecraft.client.Minecraft;
import vantage.data.FightRecord;
import vantage.data.Store;
import vantage.hud.HudEditorScreen;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;
import vantage.compat.Mc;

/** At a glance: how you're doing, your last fight, and the things you do most. */
public final class OverviewPage extends Page {
    @Override public boolean showsFights() { return true; }

    @Override public String title() { return "Overview"; }

    @Override public Theme.Icon icon() { return Theme.Icon.HOME; }

    @Override public String subtitle() { return "Your fights at a glance"; }

    /**
     * The stat grid (1.3.14): fights, your record against the players you fought (W, L, and fights that just ended),
     * win rate over fights with a result, your average fight grade (F to S), accuracy and best combo.
     */
    static String[] stats(boolean session) {
        int n = 0, hits = 0, swings = 0, best = 0, gradeSum = 0, graded = 0;
        for (FightRecord f : Store.fights()) {
            if (session && f.start < Store.SESSION_START) continue;
            n++;
            hits += f.hitsDealt;
            swings += f.swings;
            best = Math.max(best, f.bestCombo);
            if (vantage.coach.Profile.freeHit(f)) continue;
            int g = vantage.coach.Profile.fightScore(f);
            if (g >= 0) { gradeSum += g; graded++; }
        }
        int[] r = Store.record(session);
        int avg = graded == 0 ? -1 : Math.round(gradeSum / (float) graded);
        return new String[]{
                "Fights", String.valueOf(n),
                "Record", r[0] + "W " + r[1] + "L" + (r[2] > 0 ? " \u00b7 " + r[2] + " ended" : ""),
                "Win rate", Theme.pct(r[0], r[0] + r[1]),
                "Avg grade", avg < 0 ? "-" : vantage.coach.Profile.letter(avg) + " \u00b7 " + avg,
                "Accuracy", Theme.pct(hits, swings),
                "Best combo", String.valueOf(best)};
    }

    @Override public void build(MenuScreen s, Layout l) {
        int[] colors = {0, Theme.TEXT, Theme.GOOD, Theme.INFO, 0, Theme.WARN};
        l.row(new Widgets.StatGrid("This session", () -> stats(true), colors),
                new Widgets.StatGrid("All time", () -> stats(false), colors));
        l.add(new Insights());
        l.gap(6);

        // two columns: the last fight on the left, quick actions on the right
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        FightRecord last = Store.latest();
        a.card("Last fight", last == null ? null : Theme.ago(last.start));
        if (last == null) {
            a.add(new Widgets.Note(() -> "No fights yet. Hit a player to start one; it's recorded automatically."));
        } else {
            a.add(new FightsPage.FightRow(last, s, false));
            a.add(new FightsPage.GradeCard(last));
            a.row(new Widgets.Button("Watch replay", Theme.Icon.PLAY, true, () -> FightsPage.watch3d(s, last)),
                    new Widgets.Button("Copy link", Theme.Icon.PAGE, false, () -> FightsPage.page(s, last)));
        }
        a.end();

        b.card("Quick actions");
        vantage.coach.Profile.Snapshot snap = vantage.coach.Profile.snapshot(ProfilePage.shownKit());
        String tierLine = snap.count() == 0 ? "No " + (snap.kit == null ? "" : snap.kit.label + " ") + "fights yet"
                : snap.kitName() + (snap.overall < 0 ? ": not enough fights for a skill tier yet"
                : " skill " + vantage.coach.Profile.tier(snap.overall) + " " + snap.overall + "/100"
                + (snap.best < 0 ? "" : " \u00b7 best " + vantage.coach.Profile.SKILLS[snap.best] + " " + vantage.coach.Profile.letter(snap.sc[snap.best])
                + ", weakest " + vantage.coach.Profile.SKILLS[snap.weakest] + " " + vantage.coach.Profile.letter(snap.sc[snap.weakest])));
        b.add(new Widgets.ActionRow("Skill Tier", tierLine, "Open", false, () -> s.open(Pages.PROFILE)));
        b.add(new Widgets.ActionRow("Edit HUD layout", "Move and resize everything on screen", "Edit", true,
                () -> Mc.setScreen(new HudEditorScreen(s))));
        b.add(new Widgets.ActionRow("Replays", "Watch your fights back with your metrics and the coach's insights", "Open", false, () -> FightLogsPage.open(s, FightLogsPage.REPLAYS)));
        b.add(new Widgets.ActionRow("All fights", Store.fights().size() + " saved", "Open", false, () -> FightLogsPage.open(s, FightLogsPage.FIGHTS)));
        b.add(new Widgets.ActionRow("Opponents", Store.opponentCount() + " in your notebook", "Open", false, () -> FightLogsPage.open(s, FightLogsPage.OPPONENTS)));
        l.join(a, b);
    }

    /**
     * The coach's read of your recent fights in three big numbers, like the mockup's insight strip: how
     * many swings land, how many hits are sprint hits, and how many jump resets work, over your last 12
     * fights, with a line of your accuracy fight by fight. Shows nothing made up: a number without fights
     * behind it is a dash.
     */
    static final class Insights extends vantage.ui.Widget {
        static final int RECENT = 12;
        private long at;
        private String[] values = {"-", "-", "-"};
        private String[] notes = {"", "", ""};
        private float[] line = new float[0];

        Insights() { super(46); }

        private void refresh() {
            long now = System.currentTimeMillis();
            if (now - at < 1000 && at != 0) return;
            at = now;
            java.util.List<FightRecord> fs = Store.fights();
            int n = Math.min(RECENT, fs.size()), hits = 0, swings = 0, sprints = 0, ok = 0, tried = 0;
            line = new float[n];
            for (int i = 0; i < n; i++) {
                FightRecord f = fs.get(i);
                hits += f.hitsDealt;
                swings += f.swings;
                sprints += f.sprints;
                ok += f.resetsOk;
                tried += f.resetsTried;
                line[n - 1 - i] = f.swings == 0 ? -1 : f.hitsDealt / (float) f.swings;   // oldest first
            }
            values = new String[]{Theme.pct(hits, swings), Theme.pct(sprints, hits), Theme.pct(ok, tried)};
            notes = new String[]{hits + " of " + swings + " swings", sprints + " of " + hits + " hits", ok + " of " + tried + " tries"};
        }

        @Override public void render(Ctx c) {
            refresh();
            Theme.card(c.g, x, y, w, h, Theme.ROW, false);
            Theme.text(c.g, c.font, "COACH INSIGHTS", x + 8, y + 6, Theme.TEXT);
            String last = "your last " + Math.min(RECENT, Store.fights().size()) + " fights";
            Theme.small(c.g, c.font, last, x + w - 8 - Math.round(Theme.width(c.font, last) * Theme.smallScale(c.g)), y + 7, Theme.DIM);
            String[] labels = {"Accuracy", "Sprint hits", "Jump resets"};
            int sparkW = Math.min(120, w / 5), cols = 3, colW = (w - 16 - sparkW - 8) / cols;
            for (int i = 0; i < cols; i++) {
                int cx0 = x + 8 + i * colW;
                if (i > 0) c.g.fill(cx0 - 6, y + 20, cx0 - 5, y + h - 6, Theme.LINE);
                Theme.small(c.g, c.font, labels[i], cx0, y + 19, Theme.LABEL);
                c.g.push();
                c.g.translate(cx0, y + 27);
                c.g.scale(1.5f, 1.5f);
                c.g.text(c.font, values[i], 0, 0, values[i].equals("-") ? Theme.DIM : Theme.TEXT, true);
                c.g.pop();
                Theme.small(c.g, c.font, notes[i], cx0 + Math.round(Theme.width(c.font, values[i]) * 1.5f) + 6, y + 32, Theme.DIM);
            }
            // accuracy fight by fight, oldest on the left
            int sx = x + w - 8 - sparkW, sy = y + 18, sh = h - 24;
            Theme.card(c.g, sx, sy, sparkW, sh, 0x30000000, false);
            if (line.length >= 2) {
                int px = -1, py = -1;
                for (int i = 0; i < line.length; i++) {
                    if (line[i] < 0) continue;
                    int qx = sx + 5 + Math.round((sparkW - 10) * i / (float) (line.length - 1));
                    int qy = sy + sh - 4 - Math.round((sh - 8) * Math.max(0, Math.min(1, (line[i] - 0.2f) / 0.6f)));
                    int col = Theme.mix(Theme.accent(), Theme.accent2(), i / (float) (line.length - 1));
                    if (px >= 0) segment(c.g, px, py, qx, qy, col);
                    Theme.dot(c.g, qx, qy, 1, col);
                    px = qx;
                    py = qy;
                }
            } else {
                Theme.smallCentered(c.g, c.font, "a line after 2 fights", sx + sparkW / 2, sy + sh / 2 - 3, Theme.DIM);
            }
        }

        private static void segment(vantage.compat.Gfx g, int x0, int y0, int x1, int y1, int col) {
            int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
            for (int i = 0; i <= steps; i++) {
                int x = x0 + Math.round((x1 - x0) * i / (float) Math.max(1, steps)), y = y0 + Math.round((y1 - y0) * i / (float) Math.max(1, steps));
                g.fill(x, y, x + 1, y + 1, col);
            }
        }
    }
}
