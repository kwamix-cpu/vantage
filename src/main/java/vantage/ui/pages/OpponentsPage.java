package vantage.ui.pages;

import vantage.config.Prefs;
import vantage.data.Opponent;
import vantage.data.Store;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.List;

/** The notebook: everyone you've fought, your record against them, a tag and a note. */
public final class OpponentsPage extends Page {
    @Override public String title() { return "Opponents"; }

    @Override public Theme.Icon icon() { return Theme.Icon.PEOPLE; }

    @Override public String subtitle() { return "Everyone you've fought, with your notes on them"; }

    private static String noteWho = "", noteText = "";

    @Override public void build(MenuScreen s, Layout l) {
        l.card("Reminders");
        l.add(Widgets.option(Prefs.Opponents.REMINDERS));
        l.end();

        l.card("Write a note", "shows under their name here and in fight reminders");
        l.add(new Widgets.TextBox("opponents.noteWho", "Player name", () -> noteWho, v -> noteWho = v.trim(), 16, Theme.Icon.PEOPLE));
        l.add(new Widgets.TextBox("opponents.noteText", "Note, like Strafes left a lot", () -> noteText, v -> noteText = v, 120, Theme.Icon.PAGE));
        l.add(new Widgets.Button(() -> noteText.isBlank() ? "Clear note" : "Save note", Theme.Icon.PAGE, true, () -> !noteWho.isEmpty(), () -> {
            Opponent o = Store.opponentNamed(noteWho);
            o.note = noteText.trim();
            Store.save();
            s.toast(noteText.isBlank() ? "Note cleared for " + o.name + "." : "Note saved for " + o.name + ".");
            noteText = "";
            s.requestRebuild();
        }));
        l.end();

        List<Opponent> list = Store.opponentsByRecent();
        l.card(list.size() + " in your notebook", "click a tag to change it");
        if (list.isEmpty()) l.add(new Widgets.Note(() -> "Nobody yet. Everyone you fight is added here."));
        int max = Math.min(150, list.size());
        if (l.fullWidth() >= 600) {
            // wide page: two to a row
            for (int i = 0; i < max; i += 2)
                l.row(new Row(list.get(i), s), i + 1 < max ? new Row(list.get(i + 1), s) : new vantage.ui.Layout.Spacer(26));
        } else {
            for (int i = 0; i < max; i++) l.add(new Row(list.get(i), s));
        }
        l.end();
    }

    static final class Row extends Widget {
        final Opponent o;
        final MenuScreen s;
        boolean confirm;

        Row(Opponent o, MenuScreen s) {
            super(o.note == null || o.note.isEmpty() ? 26 : 36);
            this.o = o;
            this.s = s;
        }

        int tagX() { return x + w - 120; }
        int forgetX() { return x + w - 54; }

        @Override public void render(Ctx c) {
            Theme.card(c.g, x, y, w, h, hoverColor(c, Theme.ROW, Theme.ROW_HOVER), hover > 0.5f);
            Theme.leftEdge(c.g, x, y, w, h, 2, o.tagColor());
            int[] r = Store.recordAgainst(o);
            Theme.text(c.g, c.font, Theme.fit(c.font, o.name, tagX() - x - 140), x + 8, y + 5, Theme.TEXT);
            String rec = r[0] + "W " + r[1] + "L";
            Theme.text(c.g, c.font, rec, x + 8, y + 15, r[0] > r[1] ? Theme.GOOD : r[1] > r[0] ? Theme.BAD : Theme.LABEL);
            Theme.text(c.g, c.font, o.fights + " fights · " + Theme.ago(o.lastSeen), x + 14 + Theme.width(c.font, rec), y + 15, Theme.DIM);
            if (o.note != null && !o.note.isEmpty())
                Theme.text(c.g, c.font, Theme.fit(c.font, "“" + o.note + "”", w - 16), x + 8, y + 25, Theme.PINK);
            boolean th = Theme.inside(c.mx, c.my, tagX(), y + 5, 60, 14);
            Theme.box(c.g, tagX(), y + 5, 60, 14, Theme.fade(o.tagColor(), th ? 0.45f : 0.25f));
            Theme.centered(c.g, c.font, o.tagName(), tagX() + 30, y + 8, o.tagColor());
            boolean fh = Theme.inside(c.mx, c.my, forgetX(), y + 5, 48, 14);
            Theme.box(c.g, forgetX(), y + 5, 48, 14, confirm ? Theme.BAD : fh ? Theme.ROW_HOVER : Theme.CONTROL);
            Theme.centered(c.g, c.font, confirm ? "Sure?" : "Forget", forgetX() + 24, y + 8, Theme.TEXT);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            if (Theme.inside(c.mx, c.my, tagX(), y + 5, 60, 14)) {
                o.cycleTag();
                Store.touch();
                clickSound();
                return true;
            }
            if (Theme.inside(c.mx, c.my, forgetX(), y + 5, 48, 14)) {
                clickSound();
                if (!confirm) { confirm = true; return true; }
                Store.forget(o);
                s.toast("Forgot " + o.name + ".");
                s.requestRebuild();
                return true;
            }
            confirm = false;
            // anywhere else on the row: write a note about them
            noteWho = o.name;
            noteText = o.note == null ? "" : o.note;
            Widgets.TextBox.focused = null;
            clickSound();
            s.requestRebuild();
            return true;
        }

        @Override public String tooltip(Ctx c) {
            if (Theme.inside(c.mx, c.my, tagX(), y + 5, 60, 14)) return "Click to change the tag";
            if (Theme.inside(c.mx, c.my, forgetX(), y + 5, 48, 14)) return "Remove from the notebook (their fights are kept)";
            return "Click to write a note about " + o.name;
        }
    }
}
