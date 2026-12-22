package vantage.ui.pages;

import vantage.combat.BetterHitReg;
import vantage.combat.HitReg;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.data.FightRecord;
import vantage.data.Store;
import vantage.perf.GameSettings;
import vantage.perf.Performance;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/**
 * Performance: one part at a time (1.3.14), picked at the top. Overview has the presets and the game's own settings,
 * then when to slow down, what far-off things to skip, the HUD, and your connection with how your hits registered.
 */
final class PerformancePage extends Page {
    private static final String[] PARTS = {"Overview", "Frame rate", "World", "HUD", "Connection"};
    private static int part;
    private static String result;

    @Override public String title() { return "Performance"; }

    @Override public Theme.Icon icon() { return Theme.Icon.BOLT; }

    @Override public void build(MenuScreen s, Layout l) {
        if (!searching) l.add(new Widgets.Chips(PARTS, () -> part, i -> { part = i; s.requestRebuild(); }));
        l.gap(2);
        for (int i = 0; i < PARTS.length; i++) {
            if (i != part && !searching) continue;
            Layout[] c = l.columns();
            switch (i) {
                case 0 -> overview(s, c[0], c[1]);
                case 1 -> frames(c[0], c[1]);
                case 2 -> world(c[0], c[1]);
                case 3 -> hud(c[0], c[1]);
                default -> connection(s, c[0], c[1]);
            }
            l.join(c);
        }
    }

    private static void overview(MenuScreen s, Layout a, Layout b) {
        a.card("Preset");
        a.add(new Widgets.Chips(Performance.PRESETS, Performance::presetNow, i -> { Performance.preset(i); s.requestRebuild(); }));
        a.add(new Widgets.InfoRow("FPS", "", () -> String.valueOf(vantage.compat.Mc.fps()), () -> Theme.accentSoft()));
        a.add(new Widgets.InfoRow("Right now", "", Performance::state));
        a.add(Widgets.option(Prefs.Performance.FIGHT_BOOST));
        a.end();

        b.card("Game settings");
        b.add(new Widgets.ActionRow("Set the game up for FPS", "", "Apply", true,
                () -> { result = Performance.applyPreset(); s.toast(result); s.requestRebuild(); }));
        for (GameSettings.Row r : GameSettings.rows()) b.add(new Widgets.CycleRow(r.name(), r.value(), r.step()));
        b.end();
    }

    private static void frames(Layout a, Layout b) {
        a.card("While you play");
        for (GameSettings.Row r : GameSettings.frameRows()) a.add(new Widgets.CycleRow(r.name(), r.value(), r.step()));
        options(a, Prefs.Performance.MENU_FPS, Prefs.Performance.MENU_LIMIT);
        a.end();
        b.card("Away from the game");
        options(b, Prefs.Performance.BACKGROUND_FPS, Prefs.Performance.BACKGROUND_LIMIT, Prefs.Performance.MINIMIZED_PAUSE,
                Prefs.Performance.IDLE_FPS, Prefs.Performance.IDLE_MINUTES, Prefs.Performance.IDLE_LIMIT, Prefs.Performance.CLEAN_ON_TABOUT);
        b.end();
    }

    private static void world(Layout a, Layout b) {
        a.card("Mobs and objects");
        options(a, Prefs.Performance.ENTITY_CULL, Prefs.Performance.ENTITY_DISTANCE, Prefs.Performance.KEEP_STANDS,
                Prefs.Performance.ITEM_CULL, Prefs.Performance.ITEM_DISTANCE,
                Prefs.Performance.FRAME_CULL, Prefs.Performance.FRAME_DISTANCE);
        a.end();
        a.card("Nametags");
        options(a, Prefs.Performance.NAMETAG_CULL, Prefs.Performance.NAMETAG_DISTANCE, Prefs.Performance.NAMETAG_REUSE);
        a.end();
        b.card("Particles");
        options(b, Prefs.Performance.PARTICLE_CULL, Prefs.Performance.PARTICLE_DISTANCE, Prefs.Performance.PARTICLE_LIMIT);
        b.end();
        b.card("Blocks");
        options(b, Prefs.Performance.BLOCK_ENTITY_CULL, Prefs.Performance.BLOCK_ENTITY_DISTANCE,
                Prefs.Performance.SIGN_TEXT_CULL, Prefs.Performance.SIGN_TEXT_DISTANCE, Prefs.Performance.LEAF_CULL);
        b.end();
    }

    private static void hud(Layout a, Layout b) {
        a.card("Vantage HUD");
        options(a, Prefs.Performance.HUD_PICTURE, Prefs.Performance.HUD_REFRESH, Prefs.Performance.HUD_BATCH, Prefs.Performance.TEXT_CACHE);
        a.end();
        b.card("Extras");
        options(b, Prefs.Tweaks.ROLE_BADGES, Prefs.Tweaks.TAB_BADGES, Prefs.Appearance.BLUR, Prefs.Appearance.ANIMATIONS);
        b.end();
        b.card("Instant sounds");
        options(b, Prefs.Tweaks.INSTANT_MACE, Prefs.Tweaks.INSTANT_ANCHOR);
        b.end();
    }

    /** The one part of the menu that explains itself: KwamiX kept its descriptions when the others went (1.3.14). */
    private static void connection(MenuScreen s, Layout a, Layout b) {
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
        b.add(new Widgets.StatGrid("Hits this session", PerformancePage::session, good));
        b.add(new Widgets.StatGrid("Hits last fight", PerformancePage::lastFight, good));
        b.gap(6);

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
