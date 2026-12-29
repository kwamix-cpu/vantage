package vantage.ui.pages;

import vantage.config.Prefs;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/** How Vantage opens, notifications, privacy, updates, and a way to reach the team. */
public final class GeneralPage extends Page {
    private static final String[] REPORT_KINDS = {"Report a player", "Bug", "Idea", "Share last fight"};
    private static int reportKind;
    private static String reportWho = "", reportText = "";

    private static boolean attach;

    @Override public String title() { return "General"; }

    @Override public Theme.Icon icon() { return Theme.Icon.GEAR; }

    /** The update row says what's going on, as it changes. */
    @Override public int shape() { return vantage.remote.Updater.status().hashCode(); }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        if (vantage.remote.Hub.asPlayer) {
            a.card("You see Overglow as a player");
            a.add(new Widgets.Button("Back to owner", Theme.Icon.SHIELD, true, () -> { vantage.remote.Hub.asPlayer = false; s.toast("Your staff tools are back."); s.requestRebuild(); }));
            a.end();
        }
        a.card("Opening Overglow");
        options(a, Prefs.Appearance.OPENS);
        a.add(new Widgets.ActionRow("Keybinds", "", "Edit", false, () -> s.open(new KeybindsPage())));
        a.end();

        a.card("Notifications");
        options(a, Prefs.Updates.ANNOUNCEMENTS, Prefs.Appearance.TOAST_SECONDS);
        a.end();

        a.card("Privacy");
        options(a, Prefs.Tweaks.CHECK_IN, Prefs.Tweaks.SHARE_TIER, Prefs.Updates.CRASH_REPORTS, Prefs.Community.SHOW, Prefs.Community.BRING, Prefs.Community.FOLLOW, Prefs.Community.USAGE, Prefs.Community.TIPS);
        a.end();

        b.card("Updates");
        b.add(Widgets.option(Prefs.Updates.AUTO_UPDATE));
        if (vantage.remote.Updater.betaAllowed()) b.add(Widgets.option(Prefs.Updates.BETA_CHANNEL));
        boolean out = vantage.remote.Updater.waitsForYou();
        b.add(new Widgets.ActionRow("Check for updates", vantage.remote.Updater.status(), out ? "Update" : "Check", out, () -> {
            if (vantage.remote.Updater.waitsForYou()) vantage.remote.Updater.take();
            else vantage.remote.Updater.checkNow();
            s.requestRebuild();
        }));
        b.end();

        b.card("Tell the Overglow team", null);
        b.add(new Widgets.Chips(REPORT_KINDS, () -> reportKind, i -> { reportKind = i; s.requestRebuild(); }));
        if (reportKind == 3) {
            vantage.data.FightRecord last = lastReplay();
            b.add(new Widgets.Note(() -> last == null ? "No 3D replays yet. Fight someone first."
                    : "Sends your last fight (against " + last.opponent + ") to the Overglow team, so staff can watch the replay."));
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
            vantage.data.FightRecord proof = reportKind == 0 ? lastReplay() : null;
            if (proof != null) b.add(new Widgets.SwitchRow("Attach my last replay", "Your fight against " + proof.opponent + ", so staff can watch what happened", () -> attach, () -> attach = !attach));
            b.add(new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true,
                    () -> !reportText.isBlank() && (reportKind != 0 || !reportWho.isBlank()), () -> {
                String kind = reportKind == 0 ? "cheat" : reportKind == 1 ? "bug" : "feedback";
                String who = reportKind == 0 ? reportWho : null, text = reportText.trim();
                if (attach && proof != null) {
                    s.toast("Sending the replay...");
                    vantage.remote.SharedReplays.share(proof, "Report: " + who, s::toast, id -> vantage.remote.Hub.report(kind, who, text, id, s::toast));
                } else vantage.remote.Hub.report(kind, who, text, s::toast);
                attach = false;
                reportText = "";
                s.requestRebuild();
            }));
        }
        b.end();

        b.card("About");
        b.add(new Widgets.InfoRow("Overglow", "", () -> vantage.Vantage.VERSION));
        b.add(new Widgets.InfoRow("Made by", "", () -> "KwamiX", () -> Theme.accentSoft()));
        l.join(a, b);
    }

    private static void options(Layout l, vantage.config.Option<?>... os) {
        for (vantage.config.Option<?> o : os) l.add(Widgets.option(o));
    }

    /** Your newest fight with a 3D replay, or null. */
    private static vantage.data.FightRecord lastReplay() {
        vantage.data.FightRecord last = null;
        for (vantage.data.FightRecord f : vantage.data.Store.fights()) if (f.has3d() && (last == null || f.start > last.start)) last = f;
        return last;
    }
}
