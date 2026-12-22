package vantage.ui.pages;

import vantage.combat.BetterHitReg;
import vantage.combat.HitReg;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.data.FightRecord;
import vantage.data.Store;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/**
 * Your connection and how your hits registered, and how Vantage draws its own HUD. The FPS settings that were on this page
 * are in Vantix, a mod of its own since 1.3.14-beta.9.
 */
final class ConnectionPage extends Page {
    @Override public String title() { return "Connection"; }

    @Override public Theme.Icon icon() { return Theme.Icon.SIGNAL; }

    /** The one part of the menu that explains itself: KwamiX kept its descriptions when the others went (1.3.14). */
    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Connection", "your side only");
        a.add(Widgets.described(Prefs.HitReg.TCP_NODELAY));
        a.add(new Widgets.InfoRow("Status", "Whether it is active on your current connection", BetterHitReg::status,
                BetterHitReg::color));
        a.add(new Widgets.InfoRow("Hit timing", "How your hits are being confirmed on this server",
                () -> HitReg.precise() ? "Exact, to the ms" : "By hurt animation",
                () -> HitReg.precise() ? Theme.GOOD : Theme.LABEL));
        a.add(new Widgets.Note(() -> "Vanilla already sends small packets like attacks straight away (TCP_NODELAY), but "
                + "only sets it once, and a proxy or network mod can undo it. This checks your own connection every second "
                + "and puts vanilla's setting back. The server can't see it and nothing about your hits changes, so there's "
                + "nothing for an anticheat to flag. Strict servers may still ban mods by name: check their rules."));
        a.end();

        a.card("How hits are judged");
        a.add(new Widgets.Note(() -> "A hit counts as registered when the server sends back the damage event for it, and "
                + "only if it says you dealt it. The delay is timed from your attack to the server's answer. Hits thrown "
                + "into the opponent's half-second hit cooldown are counted apart, because the server ignores those by "
                + "design. Servers that send no damage events fall back to the opponent's hurt animation."));
        a.add(new Widgets.ActionRow("Reset session stats", "Start counting again from zero", "Reset", false, () -> {
            HitReg.resetSession();
            s.toast("Session hit-registration stats reset.");
        }));
        a.end();
        int[] good = {Theme.GOOD, Theme.BAD, Theme.INFO, Theme.INFO, Theme.WARN, Theme.LABEL};
        b.add(new Widgets.StatGrid("Hits this session", ConnectionPage::session, good));
        b.add(new Widgets.StatGrid("Hits last fight", ConnectionPage::lastFight, good));
        b.gap(6);
        b.card("Vantage HUD");
        b.add(Widgets.option(Prefs.Performance.HUD_PICTURE, s::requestRebuild));
        if (Prefs.Performance.HUD_PICTURE.on() || searching) options(b, Prefs.Performance.HUD_REFRESH);
        options(b, Prefs.Performance.HUD_BATCH, Prefs.Performance.TEXT_CACHE, Prefs.Performance.NAMETAG_REUSE);
        b.end();
        b.card("Instant sounds");
        options(b, Prefs.Tweaks.INSTANT_MACE, Prefs.Tweaks.INSTANT_ANCHOR);
        b.end();
        l.join(c);
    }

    private static void options(Layout l, Option<?>... os) {
        for (Option<?> o : os) l.add(Widgets.option(o));
    }

    private static String[] session() {
        int judged = HitReg.sOk + HitReg.sFail;
        return new String[]{
                "Registered", HitReg.pct(HitReg.sOk, judged),
                "Ghost hits", String.valueOf(HitReg.sFail),
                "Avg delay", HitReg.sOk == 0 ? "-" : HitReg.sDelayAvg() + " ms",
                "Best delay", HitReg.sBest < 0 ? "-" : HitReg.sBest + " ms",
                "In cooldown", String.valueOf(HitReg.sCooldown),
                "Hits judged", String.valueOf(judged)};
    }

    private static String[] lastFight() {
        FightRecord f = Store.latest();
        if (f == null) return new String[]{"Registered", "-", "Ghost hits", "-", "Avg delay", "-"};
        int judged = f.regOk + f.regFail;
        return new String[]{
                "Registered", HitReg.pct(f.regOk, judged),
                "Ghost hits", String.valueOf(f.regFail),
                "Avg delay", f.regOk == 0 ? "-" : f.regDelay + " ms",
                "In cooldown", String.valueOf(f.regCooldown),
                "Opponent", f.opponent,
                "When", Theme.ago(f.start)};
    }
}
