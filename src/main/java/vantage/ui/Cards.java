package vantage.ui;

import net.minecraft.client.gui.Font;
import vantage.compat.Gfx;

import java.util.ArrayList;
import java.util.List;

/** The bigger pieces of the Stats and Community pages (2.0.0-beta.2): players with their face and buttons, goals with a bar, the podium. */
public final class Cards {
    private Cards() {}

    /** One thing to do with a player. A quiet one is only its picture. */
    public record Act(String name, Theme.Icon icon, boolean primary, boolean quiet, Runnable run) {}

    /** A player on one row: their face with a dot while they're online, their name, a line about them, and what you can do. */
    public static final class Person extends Widget {
        private static final int H = 28, BTN = 16;
        private final String name, sub;
        private final int subColor;
        /** Null when it doesn't matter whether they're online. */
        private final Boolean on;
        private final List<Act> acts;
        private int[] bx = new int[0], bw = new int[0];
        private String tip;

        /** More about them, when you point at the row. */
        public Person tip(String text) {
            tip = text;
            return this;
        }

        public Person(String name, String sub, int subColor, Boolean on, Act... acts) {
            super(H);
            this.name = name;
            this.sub = sub == null ? "" : sub;
            this.subColor = subColor;
            this.on = on;
            this.acts = List.of(acts);
        }

        @Override public void measure(Font f) {
            int n = acts.size();
            bx = new int[n];
            bw = new int[n];
            int total = 0;
            for (int i = 0; i < n; i++) {
                bw[i] = acts.get(i).quiet ? BTN + 2 : Theme.width(f, acts.get(i).name) + 25;
                total += bw[i] + 4;
            }
            boolean small = total > w - 40 - Math.min(110, Theme.width(f, name));   // no room for their words: the pictures alone
            int at = w - 6;
            for (int i = n - 1; i >= 0; i--) {
                if (small) bw[i] = BTN + 2;
                at -= bw[i];
                bx[i] = at;
                at -= 4;
            }
        }

        private int at(Ctx c) {
            for (int i = 0; i < bx.length; i++) if (Theme.inside(c.mx, c.my, x + bx[i], y + (h - BTN) / 2, bw[i], BTN)) return i;
            return -1;
        }

        @Override public void render(Ctx c) {
            hoverColor(c, 0, 0);
            Theme.box(c.g, x, y, w, h, Theme.alpha(0xFFFFFF, Math.round(9 + 14 * hover)));
            You.face(c.g, c.font, name, x + 6, y + 6, 16);
            if (on != null) {
                Theme.box(c.g, x + 17, y + 17, 7, 7, 0xFF0E1724);
                Theme.box(c.g, x + 18, y + 18, 5, 5, on ? Theme.GOOD : Theme.DIM);
            }
            int room = (bx.length == 0 ? w - 6 : bx[0] - 6) - 30;
            Theme.text(c.g, c.font, Theme.fit(c.font, name, room), x + 30, y + (sub.isEmpty() ? 10 : 5), on != null && !on ? Theme.LABEL : Theme.TEXT);
            if (!sub.isEmpty()) Theme.text(c.g, c.font, Theme.fit(c.font, sub, room), x + 30, y + 16, subColor);
            int hot = at(c);
            for (int i = 0; i < bx.length; i++) {
                Act a = acts.get(i);
                Widgets.button(c.g, c.font, x + bx[i], y + (h - BTN) / 2, bw[i], BTN, bw[i] > BTN + 2 ? a.name : "", a.icon, a.primary, i == hot, true);
            }
        }

        @Override public String tooltip(Ctx c) {
            int i = at(c);
            return i < 0 ? tip : bw[i] <= BTN + 2 ? acts.get(i).name : null;
        }

        @Override public boolean click(Ctx c, int b) {
            int i = at(c);
            if (b != 0 || i < 0) return false;
            clickSound();
            acts.get(i).run.run();
            return true;
        }
    }

    /** Something to reach: its name, how far you are, and a bar. A done one is ticked. */
    public static final class Goal extends Widget {
        private final String name, sub;
        private final long have, need;
        private final boolean done;

        public Goal(String name, String sub, long have, long need, boolean done) {
            super(sub == null || sub.isEmpty() ? 24 : 35);
            this.name = name;
            this.sub = sub == null ? "" : sub;
            this.have = have;
            this.need = Math.max(1, need);
            this.done = done;
        }

        @Override public void render(Ctx c) {
            hoverColor(c, 0, 0);
            Theme.box(c.g, x, y, w, h, Theme.alpha(0xFFFFFF, Math.round(9 + 14 * hover)));
            String at = done ? "Done" : have + " / " + need;
            int tx = x + 8;
            if (done) {
                Theme.icon(c.g, Theme.Icon.CHECK, tx, y + 5, Theme.GOOD);
                tx += 13;
            }
            Theme.right(c.g, c.font, at, x + w - 8, y + 5, done ? Theme.GOOD : Theme.LABEL);
            Theme.text(c.g, c.font, Theme.fit(c.font, name, x + w - 20 - Theme.width(c.font, at) - tx), tx, y + 5, Theme.TEXT);
            if (!sub.isEmpty()) Theme.text(c.g, c.font, Theme.fit(c.font, sub, w - 16), x + 8, y + 16, Theme.DIM);
            bar(c.g, x + 8, y + h - 6, w - 16, 3, done ? 1 : have / (float) need, done ? Theme.GOOD : Theme.accent());
        }
    }

    /** One answer of a vote you've voted in: how much of the votes it got, as the row's own fill. */
    public static final class Answer extends Widget {
        private final String name;
        private final long votes;
        private final int percent;
        private final boolean mine;

        public Answer(String name, long votes, long all, boolean mine) {
            super(20);
            this.name = name;
            this.votes = votes;
            this.percent = (int) (votes * 100 / Math.max(1, all));
            this.mine = mine;
        }

        @Override public void render(Ctx c) {
            Theme.box(c.g, x, y, w, h, 0x0CFFFFFF);
            int fill = w * percent / 100;
            if (fill > 2) Theme.box(c.g, x, y, fill, h, mine ? Theme.alpha(Theme.accent(), 0x4C) : 0x22BFD6F5);
            String at = percent + "%";
            Theme.right(c.g, c.font, at, x + w - 8, y + 6, mine ? 0xFFFFFFFF : Theme.LABEL);
            int tx = x + 8;
            if (mine) {
                Theme.icon(c.g, Theme.Icon.CHECK, tx, y + 6, Theme.accent());
                tx += 13;
            }
            Theme.text(c.g, c.font, Theme.fit(c.font, name, x + w - 44 - tx), tx, y + 6, mine ? 0xFFFFFFFF : Theme.TEXT);
        }

        @Override public String tooltip(Ctx c) { return Theme.count(votes, "vote"); }
    }

    /** Someone on a leaderboard. */
    public record Ranked(int place, String name, String sub, String tier, long points, boolean pinned) {}

    private static final int[] MEDALS = {0xFFFFD257, 0xFFC9D4E3, 0xFFE09A5F};

    /** The first three, the winner in the middle and highest. */
    public static final class Podium extends Widget {
        private final List<Ranked> top;

        public Podium(List<Ranked> top) {
            super(112);
            this.top = List.copyOf(top.subList(0, Math.min(3, top.size())));
        }

        @Override public void render(Ctx c) {
            int[] spot = {1, 0, 2}, step = {44, 36, 29};
            int cw = Math.min(150, (w - 12) / 3), x0 = x + (w - cw * 3 - 12) / 2;
            for (int i = 0; i < top.size(); i++) {
                Ranked r = top.get(i);
                int bx = x0 + spot[i] * (cw + 6), by = y + h - step[i], mid = bx + cw / 2, medal = MEDALS[i];
                Theme.boxPart(c.g, bx, by, cw, step[i] + 4, Theme.alpha(medal, 0x2C), bx, by, bx + cw, y + h);
                c.g.fill(bx + 1, by, bx + cw - 1, by + 2, medal);
                Theme.centered(c.g, c.font, r.points + " pts", mid, by + 7, Theme.TEXT);
                Theme.smallCentered(c.g, c.font, r.sub, mid, by + 18, Theme.LABEL);
                Theme.centered(c.g, c.font, Theme.fit(c.font, r.name, cw - 4), mid, by - 12, me(r.name) ? Theme.accentSoft() : Theme.TEXT);
                You.face(c.g, c.font, r.name, mid - 12, by - 40, 24);
                Theme.box(c.g, mid + 7, by - 44, 11, 11, medal);
                Theme.textFlat(c.g, c.font, String.valueOf(r.place), mid + 13 - Theme.width(c.font, String.valueOf(r.place)) / 2, by - 42, 0xFF10202E);
            }
        }
    }

    /** A leaderboard row: the place, their face and name, their tier, and points as a bar against the first. */
    public static final class Rank extends Widget {
        private final Ranked r;
        private final long most;

        public Rank(Ranked r, long most) {
            super(22);
            this.r = r;
            this.most = Math.max(1, most);
        }

        @Override public void render(Ctx c) {
            boolean me = me(r.name);
            hoverColor(c, 0, 0);
            if (me) Theme.frame(c.g, x, y, w, h, Theme.alpha(Theme.accent(), 0x26), Theme.alpha(Theme.accent(), 0x90));
            else Theme.box(c.g, x, y, w, h, Theme.alpha(0xFFFFFF, Math.round(9 + 14 * hover)));
            Theme.right(c.g, c.font, String.valueOf(r.place), x + 20, y + 7, r.place <= 3 ? MEDALS[r.place - 1] : Theme.DIM);
            You.face(c.g, c.font, r.name, x + 26, y + 4, 14);
            String pts = r.points + " pts";
            Theme.right(c.g, c.font, pts, x + w - 8, y + 7, Theme.TEXT);
            int right = x + w - 58;
            if (w > 330) {
                int bw = Math.min(110, w / 5);
                bar(c.g, right - bw, y + 9, bw, 4, r.points / (float) most, me ? Theme.accent() : 0xFF6E8199);
                right -= bw + 12;
            }
            int nx = x + 46;
            String n = Theme.fit(c.font, r.name, Math.max(30, right - nx - 70));
            Theme.text(c.g, c.font, n, nx, y + 7, me ? 0xFFFFFFFF : Theme.TEXT);
            nx += Theme.width(c.font, n) + 6;
            if (r.pinned) { Theme.icon(c.g, Theme.Icon.STAR, nx, y + 7, Theme.WARN); nx += 13; }
            if (!r.tier.isEmpty()) {
                int tw = Theme.width(c.font, r.tier) + 8;
                Theme.box(c.g, nx, y + 5, tw, 12, 0x24BFD6F5);
                Theme.text(c.g, c.font, r.tier, nx + 4, y + 7, Theme.LABEL);
                nx += tw + 6;
            }
            int sw = Theme.width(c.font, r.sub);
            if (nx + sw + 8 < right) Theme.right(c.g, c.font, r.sub, right, y + 7, Theme.DIM);
        }
    }

    private static boolean me(String name) { return name.equalsIgnoreCase(You.name()); }

    /** One big number: a picture, what it is, all of it, and how this session went. */
    public record Number(Theme.Icon icon, String name, String value, String session, int color) {}

    /** Your numbers in one row (two when it's narrow). */
    public static final class Numbers extends Widget {
        private final java.util.function.Supplier<List<Number>> get;
        private List<Number> shown = new ArrayList<>();
        private long at;

        public Numbers(java.util.function.Supplier<List<Number>> get) {
            super(54);
            this.get = get;
        }

        private int cols() { return w >= 540 ? Math.max(1, shown.size()) : w >= 300 ? 3 : 2; }

        @Override public void measure(Font f) {
            shown = get.get();
            h = (shown.size() + cols() - 1) / cols() * 58 - 4;
        }

        @Override public void render(Ctx c) {
            long now = System.currentTimeMillis();
            if (now - at > 1000) {
                shown = get.get();
                at = now;
            }
            int cols = cols(), cw = (w - (cols - 1) * 6) / cols;
            for (int i = 0; i < shown.size(); i++) {
                Number n = shown.get(i);
                int bx = x + i % cols * (cw + 6), by = y + i / cols * 58;
                Theme.frame(c.g, bx, by, cw, 54, Widgets.CardBg.CARD_FILL, 0x14FFFFFF);
                Theme.icon(c.g, n.icon, bx + 9, by + 8, n.color);
                Theme.text(c.g, c.font, Theme.fit(c.font, n.name, cw - 28), bx + 22, by + 8, Theme.LABEL);
                float s = Math.min(1.8f, (cw - 18) / (float) Math.max(1, Theme.width(c.font, n.value)));
                c.g.push();
                c.g.translate(bx + 9, by + 28 - 4 * s);
                c.g.scale(s, s);
                Theme.text(c.g, c.font, n.value, 0, 0, Theme.TEXT);
                c.g.pop();
                Theme.small(c.g, c.font, Theme.fit(c.font, n.session, (int) ((cw - 16) / Theme.smallScale(c.g))), bx + 9, by + 42, Theme.DIM);
            }
        }
    }

    static void bar(Gfx g, int x, int y, int w, int h, float share, int color) {
        Theme.pill(g, x, y, w, h, 0x26BFD6F5);
        int fill = Math.round(w * Math.max(0, Math.min(1, share)));
        if (fill > 0) Theme.pill(g, x, y, Math.max(h, fill), h, color);
    }
}
