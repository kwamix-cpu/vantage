package vantage.ui.pages;

import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.hud.Hud;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/** How Vantage opens, sounds, notifications, backups and resets, updates, and a way to reach the team. */
public final class GeneralPage extends Page {
    private static final String[] REPORT_KINDS = {"Report a player", "Bug", "Idea", "Share last fight"};
    private static int reportKind;
    private static String reportWho = "", reportText = "";

    static boolean confirm;
    private static boolean attach;

    @Override public String title() { return "General"; }

    @Override public Theme.Icon icon() { return Theme.Icon.GEAR; }

    /** The backup waiting for a second click on Restore or Delete, so one slip doesn't lose anything. */
    static String sureOf;

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        if (vantage.remote.Hub.asPlayer) {
            a.card("You see Vantage as a player");
            a.add(new Widgets.Button("Back to owner", Theme.Icon.SHIELD, true, () -> { vantage.remote.Hub.asPlayer = false; s.toast("Your staff tools are back."); s.requestRebuild(); }));
            a.end();
        }
        a.card("Opening Vantage");
        options(a, Prefs.Appearance.OPENS);
        a.add(new Widgets.ActionRow("Keybinds", "", "Edit", false, () -> s.open(new KeybindsPage())));
        a.end();

        a.card("Sounds");
        options(a, Prefs.Appearance.SOUNDS, Prefs.Appearance.CLICK_VOLUME, Prefs.Appearance.CLICK_PITCH, Prefs.Combat.HIT_SOUNDS);
        a.end();

        a.card("Notifications");
        options(a, Prefs.Updates.ANNOUNCEMENTS, Prefs.Combat.CHAT_SUMMARY, Prefs.Appearance.TOAST_SECONDS);
        a.end();

        a.card("Online");
        options(a, Prefs.Tweaks.CHECK_IN, Prefs.Tweaks.SHARE_TIER, Prefs.Updates.CRASH_REPORTS, Prefs.Community.SHOW, Prefs.Community.USAGE, Prefs.Community.TIPS);
        a.end();

        a.card("Backup");
        a.row(new Widgets.Button("Back up now", Theme.Icon.PAGE, true, () -> {
                    String n = Settings.backup();
                    s.toast(n == null ? "Couldn't save the backup." : "Backed up as " + n + ".");
                    s.requestRebuild();
                }),
                new Widgets.Button("Open folder", Theme.Icon.LIST, false, () -> vantage.replay.FightExport.open(Settings.dir().resolve("backups"))));
        a.row(new Widgets.Button("Copy settings", Theme.Icon.PAGE, false, () -> {
                    net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(Settings.export());
                    s.toast("Your settings are copied. Paste them into Vantage on another PC, or send them to a friend.");
                }),
                new Widgets.Button("Paste settings", Theme.Icon.RESET, false, () -> {
                    String had = Settings.backup();
                    boolean ok = Settings.paste(net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard());
                    if (!ok && had != null) Settings.deleteBackup(had);
                    s.toast(ok ? "Pasted. What you had is under Backup" + (had == null ? "." : " as " + had + ".") : "Copy Vantage settings first.");
                    s.requestRebuild();
                }));
        int shown = 0;
        for (String n : Settings.backups()) {
            if (++shown > 5) break;
            boolean sure = n.equals(sureOf);
            a.add(new Widgets.ActionRow(n, "", sure ? "Sure?" : "Restore", false, () -> {
                if (!sure) { sureOf = n; s.requestRebuild(); return; }
                sureOf = null;
                s.toast(Settings.restore(n) ? "Restored " + n + "." : "Couldn't read that backup.");
                s.requestRebuild();
            }));
        }
        a.end();

        a.card("Reset");
        a.row(new Widgets.Button("Reset HUD layout", Theme.Icon.MOVE, false, () -> {
                    Hud.resetAllLayouts();
                    s.toast("Every HUD element is back in its starting place.");
                }),
                new Widgets.Button("Reset keybinds", Theme.Icon.KEYS, false, () -> {
                    for (vantage.Binds.Bind bind : vantage.Binds.all()) vantage.compat.Hooks.resetBind(bind.key());
                    s.toast("Every Vantage keybind is back to its default.");
                }));
        a.add(new Widgets.ActionRow("Reset every setting", "", confirm ? "Sure?" : "Reset", false, () -> {
            if (!confirm) { confirm = true; s.requestRebuild(); return; }
            confirm = false;
            String had = Settings.backup();
            Settings.resetAll("");
            Hud.resetAllLayouts();
            vantage.remote.DefaultProfile.apply();
            s.toast("Every setting is back to default." + (had == null ? "" : " What you had is under Backup."));
            s.requestRebuild();
        }));
        a.end();

        b.card("Updates");
        b.add(Widgets.option(Prefs.Updates.AUTO_UPDATE));
        b.add(new Widgets.ActionRow("Check for updates", vantage.remote.Updater.status(), "Check", false, () -> {
            vantage.remote.Updater.checkNow();
            s.toast("Checking for a new Vantage release...");
        }));
        if (vantage.remote.Updater.betaAllowed()) b.add(Widgets.option(Prefs.Updates.BETA_CHANNEL));
        b.end();

        b.card("Sharing");
        b.add(Widgets.option(Prefs.Share.PAGE_URL));
        b.end();

        b.card("Tell the Vantage team", null);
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
        b.add(new Widgets.InfoRow("Vantage", "", () -> vantage.Vantage.VERSION));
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
