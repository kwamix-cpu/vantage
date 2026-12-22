package vantage.ui.pages;

import vantage.combat.BetterHitReg;
import vantage.combat.HitReg;
import vantage.config.BoolOption;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.data.FightRecord;
import vantage.data.Store;
import vantage.perf.GameSettings;
import vantage.perf.Performance;
import vantage.perf.Vantix;
import vantage.perf.Walls;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/**
 * Vantix, called Performance before 1.3.14-beta.7: what most people need on one page, the engine's own switches and the
 * mods that run with it on a second, every other setting on a third, and your connection with how your hits registered on
 * a fourth.
 */
final class PerformancePage extends Page {
    private static final String[] PARTS = {"Main", "Engine", "All settings", "Connection"};
    private static int part;

    @Override public String title() { return "Vantix"; }

    @Override public Theme.Icon icon() { return Theme.Icon.BOLT; }

    @Override public void build(MenuScreen s, Layout l) {
        if (!searching) l.add(new Widgets.Chips(PARTS, () -> part, i -> { part = i; s.requestRebuild(); }));
        l.gap(2);
        for (int i = 0; i < PARTS.length; i++) {
            if (i != part && !searching) continue;
            Layout[] c = l.columns();
            switch (i) {
                case 0 -> main(s, c[0], c[1]);
                case 1 -> engine(s, c[0], c[1]);
                case 2 -> all(s, c[0], c[1]);
                default -> connection(s, c[0], c[1]);
            }
            l.join(c);
        }
    }

    private static void main(MenuScreen s, Layout a, Layout b) {
        a.card("Quick setup");
        boolean undo = Performance.canUndo();
        a.add(new Widgets.ActionRow(undo ? "FPS boosted" : "Boost my FPS", "", undo ? "Undo" : "Boost", !undo, () -> {
            if (undo) {
                Performance.undoBoost();
                s.toast("Everything is back to how it was.");
            } else {
                s.toast(Performance.boost());
            }
            s.requestRebuild();
        }));
        a.add(new Widgets.Chips(Performance.PRESETS, Performance::presetNow, i -> { Performance.preset(i); s.requestRebuild(); }));
        a.add(new Widgets.InfoRow("FPS", "", () -> String.valueOf(vantage.compat.Mc.fps()), () -> Theme.accentSoft()));
        a.add(new Widgets.InfoRow("Right now", "", Performance::state));
        a.end();

        a.card("Boosts");
        a.add(Walls.handledElsewhere() ? new Widgets.InfoRow(Prefs.Performance.WALL_CULL.label, "", () -> "Done by EntityCulling")
                : Widgets.option(Prefs.Performance.WALL_CULL));
        with(s, a, Prefs.Performance.AUTO_BOOST, Prefs.Performance.AUTO_TARGET);
        a.add(Widgets.option(Prefs.Performance.FIGHT_BOOST));
        a.end();

        b.card("Minecraft's settings");
        for (GameSettings.Row r : GameSettings.frameRows()) b.add(new Widgets.CycleRow(r.name(), r.value(), r.step()));
        for (GameSettings.Row r : GameSettings.rows()) b.add(new Widgets.CycleRow(r.name(), r.value(), r.step()));
        b.end();
    }

    private static void engine(MenuScreen s, Layout a, Layout b) {
        String version = Vantix.version();
        a.card("Vantix " + (version == null ? "" : version));
        if (version == null) a.add(new Widgets.InfoRow("Engine", "", () -> "Your own Polydium runs instead"));
        for (Vantix.Switch o : Vantix.switches()) a.add(new Widgets.CycleRow(o.name(), () -> o.on() ? "On" : "Off", i -> o.flip()));
        a.end();
        b.card("Runs with it");
        for (Vantix.Part p : Vantix.PARTS) b.add(new Widgets.InfoRow(p.does(), "", p::state));
        b.end();
    }

    private static void all(MenuScreen s, Layout a, Layout b) {
        a.card("Mobs and objects");
        with(s, a, Prefs.Performance.ENTITY_CULL, Prefs.Performance.ENTITY_DISTANCE);
        with(s, a, Prefs.Performance.ITEM_CULL, Prefs.Performance.ITEM_DISTANCE);
        with(s, a, Prefs.Performance.FRAME_CULL, Prefs.Performance.FRAME_DISTANCE);
        with(s, a, Prefs.Performance.NAMETAG_CULL, Prefs.Performance.NAMETAG_DISTANCE);
        options(a, Prefs.Performance.KEEP_STANDS, Prefs.Performance.NAMETAG_REUSE);
        a.end();
        a.card("Blocks");
        with(s, a, Prefs.Performance.BLOCK_ENTITY_CULL, Prefs.Performance.BLOCK_ENTITY_DISTANCE);
        with(s, a, Prefs.Performance.SIGN_TEXT_CULL, Prefs.Performance.SIGN_TEXT_DISTANCE);
        options(a, Prefs.Performance.LEAF_CULL);
        a.end();
        a.card("Particles");
        with(s, a, Prefs.Performance.PARTICLE_CULL, Prefs.Performance.PARTICLE_DISTANCE);
        options(a, Prefs.Performance.PARTICLE_LIMIT);
        a.end();

        b.card("Lower FPS when you don't need it");
        with(s, b, Prefs.Performance.MENU_FPS, Prefs.Performance.MENU_LIMIT);
        with(s, b, Prefs.Performance.BACKGROUND_FPS, Prefs.Performance.BACKGROUND_LIMIT);
        with(s, b, Prefs.Performance.IDLE_FPS, Prefs.Performance.IDLE_MINUTES, Prefs.Performance.IDLE_LIMIT);
        options(b, Prefs.Performance.MINIMIZED_PAUSE, Prefs.Performance.CLEAN_ON_TABOUT);
        b.end();
        b.card("Vantage HUD");
        with(s, b, Prefs.Performance.HUD_PICTURE, Prefs.Performance.HUD_REFRESH);
        options(b, Prefs.Performance.HUD_BATCH, Prefs.Performance.TEXT_CACHE, Prefs.Tweaks.ROLE_BADGES, Prefs.Tweaks.TAB_BADGES,
                Prefs.Appearance.BLUR, Prefs.Appearance.ANIMATIONS);
        b.end();
        b.card("Instant sounds");
        options(b, Prefs.Tweaks.INSTANT_MACE, Prefs.Tweaks.INSTANT_ANCHOR);
        b.end();
    }

    /** A switch, and the settings that go with it only while it's on. */
    private static void with(MenuScreen s, Layout l, BoolOption on, Option<?>... more) {
        l.add(Widgets.option(on, s::requestRebuild));
        if (on.on() || searching) options(l, more);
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
