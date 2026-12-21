package vantage.ui.pages;

import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.hud.Hud;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/** Sharing, resetting settings, and about Vantage. */
public final class GeneralPage extends Page {
    private static final String[] REPORT_KINDS = {"Report a player", "Bug", "Idea", "Share last fight"};
    private static int reportKind;
    private static String reportWho = "", reportText = "";

    private static boolean confirm;

    @Override public String title() { return "General"; }

    @Override public Theme.Icon icon() { return Theme.Icon.GEAR; }

    @Override public String subtitle() { return "Sharing, reset and about"; }

    @Override public void build(MenuScreen s, Layout l) {
        // two columns: sharing and reset on the left, about on the right
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Sharing");
        a.add(Widgets.option(Prefs.Share.PAGE_URL));
        a.end();

        a.card("Reset");
        a.add(new Widgets.ActionRow("Reset every setting", "Puts every option and the HUD layout back to default. Fights and opponents are kept.",
                confirm ? "Sure?" : "Reset", false, () -> {
            if (!confirm) { confirm = true; s.requestRebuild(); return; }
            confirm = false;
            Settings.resetAll("");
            Hud.resetAllLayouts();
            s.toast("Every setting is back to default.");
            s.requestRebuild();
        }));
        a.end();

        b.card("Updates");
        b.add(Widgets.option(Prefs.Updates.AUTO_UPDATE));
        b.add(new Widgets.ActionRow("Check for updates", vantage.remote.Updater.status(), "Check", false, () -> {
            vantage.remote.Updater.checkNow();
            s.toast("Checking for a new Vantage release...");
        }));
        b.add(Widgets.option(Prefs.Updates.ANNOUNCEMENTS));
        if (vantage.remote.Updater.betaAllowed()) b.add(Widgets.option(Prefs.Updates.BETA_CHANNEL));
        b.add(Widgets.option(Prefs.Updates.CRASH_REPORTS));
        b.end();

        b.card("Tell the Vantage team", "reports, bugs and ideas");
        b.add(new Widgets.Chips(REPORT_KINDS, () -> reportKind, i -> { reportKind = i; s.requestRebuild(); }));
        if (reportKind == 3) {
            vantage.data.FightRecord last = lastReplay();
            b.add(new Widgets.Note(() -> last == null ? "No 3D replays yet. Fight someone first."
                    : "Sends your last fight (against " + last.opponent + ") to the Vantage team, so staff can watch the replay."));
            b.add(new Widgets.TextBox("general.shareNote", "Note for staff (optional), like Look at his reach", () -> reportText, v -> reportText = v, 200, Theme.Icon.PAGE));
            b.add(new Widgets.Button(() -> "Share with staff", Theme.Icon.PLAY, true, () -> last != null, () -> {
                vantage.remote.SharedReplays.share(last, reportText.isBlank() ? null : reportText.trim(), s::toast);
                s.toast("Sharing your last fight...");
                reportText = "";
                s.requestRebuild();
            }));
        } else {
            if (reportKind == 0) b.add(new Widgets.TextBox("general.reportWho", "Player name", () -> reportWho, v -> reportWho = v.trim(), 16, Theme.Icon.PEOPLE));
            b.add(new Widgets.TextBox("general.reportText", reportKind == 0 ? "What did they do?" : reportKind == 1 ? "What went wrong?" : "Your idea or feedback",
                    () -> reportText, v -> reportText = v, 400, Theme.Icon.PAGE));
            b.add(new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true,
                    () -> !reportText.isBlank() && (reportKind != 0 || !reportWho.isBlank()), () -> {
                String kind = reportKind == 0 ? "cheat" : reportKind == 1 ? "bug" : "feedback";
                vantage.remote.Hub.report(kind, reportKind == 0 ? reportWho : null, reportText.trim(), msg -> { s.toast(msg); });
                reportText = "";
                s.requestRebuild();
            }));
            b.add(new Widgets.Note(() -> "Vantage signs you in with your Minecraft account by itself, so nobody can send as you."));
        }
        b.end();

        b.card("About");
        b.add(new Widgets.InfoRow("Vantage", "Fight tracking, HUD, optimizer and replays", () -> vantage.Vantage.VERSION));
        b.add(new Widgets.InfoRow("Made by", "", () -> "KwamiX", () -> Theme.accentSoft()));
        l.join(a, b);
    }

    /** Your newest fight with a 3D replay, or null. */
    private static vantage.data.FightRecord lastReplay() {
        vantage.data.FightRecord last = null;
        for (vantage.data.FightRecord f : vantage.data.Store.fights()) if (f.has3d() && (last == null || f.start > last.start)) last = f;
        return last;
    }
}
