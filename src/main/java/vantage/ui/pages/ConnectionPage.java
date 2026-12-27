package vantage.ui.pages;

import vantage.combat.HitReg;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.data.FightRecord;
import vantage.data.Store;
import vantage.net.LinkHealth;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/**
 * Your connection and how your hits registered, and how Vantage draws its own HUD.
 */
final class ConnectionPage extends Page {
    @Override public String title() { return "Connection"; }

    @Override public Theme.Icon icon() { return Theme.Icon.SIGNAL; }

    /** The one part of the menu that explains itself: KwamiX kept its descriptions when the others went (1.3.14). */
    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.add(new Widgets.StatGrid("Right now", ConnectionPage::now, NOW));
        a.gap(6);
        a.card("Connection", "your side only");
        a.add(Widgets.described(Prefs.HitReg.TCP_NODELAY));
        a.add(Widgets.described(Prefs.HitReg.INSTANT));
        a.add(Widgets.described(Prefs.HitReg.INSTANT_SOUNDS));
        a.add(Widgets.described(Prefs.HitReg.LOW_PING));
        a.add(Widgets.described(Prefs.HitReg.FAST_ADDRESS));
        a.add(new Widgets.Note(() -> LinkHealth.throughProxy()
                ? "You're connected through a program on this PC, like a proxy. Vantage can't speed up its connection to the server."
                : "No mod can shorten the distance to a server. This keeps your PC and Vantage from adding to it."));
        a.end();

        a.card("How hits are judged");
        a.add(new Widgets.Note(() -> "Too early: they were still in their half-second hit cooldown. Lag spike: the connection "
                + "stopped for a moment. Not taken: neither, the server just didn't count it. The server never says why, so "
                + "these are a best guess."));
        a.add(new Widgets.ActionRow("Reset session stats", "Start counting again from zero", "Reset", false, () -> {
            HitReg.resetSession();
            s.toast("Session hit-registration stats reset.");
        }));
        a.end();
        b.add(new Widgets.StatGrid("Hits this session", ConnectionPage::session, Theme.GOOD, Theme.WARN, Theme.BAD, Theme.BAD, Theme.INFO, Theme.INFO));
        b.add(new Widgets.StatGrid("Hits last fight", ConnectionPage::lastFight, Theme.GOOD, Theme.WARN, Theme.BAD, Theme.INFO, Theme.LABEL, Theme.LABEL));
        b.gap(6);
        b.card("Vantage HUD");
        b.add(Widgets.option(Prefs.Performance.HUD_PICTURE, s::requestRebuild));
        if (Prefs.Performance.HUD_PICTURE.on() || searching) options(b, Prefs.Performance.HUD_REFRESH);
        options(b, Prefs.Performance.HUD_BATCH, Prefs.Performance.TEXT_CACHE, Prefs.Performance.NAMETAG_REUSE, Prefs.Performance.MOVING_CAPES);
        b.end();
        b.card("Instant sounds");
        options(b, Prefs.Tweaks.INSTANT_MACE, Prefs.Tweaks.INSTANT_ANCHOR);
        b.end();
        l.join(c);
    }

    private static void options(Layout l, Option<?>... os) {
        for (Option<?> o : os) l.add(Widgets.option(o));
    }

    /** The colours of {@link #now}, filled in with it. */
    private static final int[] NOW = new int[6];

    private static String[] now() {
        NOW[0] = LinkHealth.statusColor();
        NOW[1] = LinkHealth.sendColor();
        NOW[2] = LinkHealth.serverColor();
        NOW[4] = LinkHealth.spikes() <= 0 ? 0 : Theme.WARN;
        return new String[]{
                "Status", LinkHealth.status(),
                "Wait on your PC", LinkHealth.sendWait(),
                "Server speed", LinkHealth.serverSpeed(),
                "Ping", LinkHealth.ping(),
                "Lag spikes", LinkHealth.spikes() < 0 ? "-" : LinkHealth.spikes() + " in 30 s",
                "Hits timed by", HitReg.precise() ? "Server" : "Animation"};
    }

    private static String[] session() {
        int judged = HitReg.sOk + HitReg.sFail;
        return new String[]{
                "Registered", HitReg.pct(HitReg.sOk, judged),
                "Too early", String.valueOf(HitReg.sCooldown),
                "Lag spike", String.valueOf(HitReg.sLag),
                "Not taken", String.valueOf(HitReg.sFail - HitReg.sLag),
                "Avg delay", HitReg.sOk == 0 ? "-" : HitReg.sDelayAvg() + " ms",
                "Best delay", HitReg.sBest < 0 ? "-" : HitReg.sBest + " ms"};
    }

    private static String[] lastFight() {
        FightRecord f = Store.latest();
        if (f == null) return new String[]{"Registered", "-", "Too early", "-", "Didn't count", "-", "Avg delay", "-"};
        int judged = f.regOk + f.regFail;
        return new String[]{
                "Registered", HitReg.pct(f.regOk, judged),
                "Too early", String.valueOf(f.regCooldown),
                "Didn't count", String.valueOf(f.regFail),
                "Avg delay", f.regOk == 0 ? "-" : f.regDelay + " ms",
                "Opponent", f.opponent,
                "When", Theme.ago(f.start)};
    }
}
