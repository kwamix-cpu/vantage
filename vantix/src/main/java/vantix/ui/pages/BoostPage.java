package vantix.ui.pages;

import vantix.compat.Mc;
import vantix.config.Prefs;
import vantix.perf.GameSettings;
import vantix.perf.Performance;
import vantix.perf.Walls;
import vantix.ui.Layout;
import vantix.ui.MenuScreen;
import vantix.ui.Page;
import vantix.ui.Theme;
import vantix.ui.Widgets;

/** One click for more FPS, the presets, and the boosts that matter most. */
final class BoostPage extends Page {
    @Override public String title() { return "Boost"; }

    @Override public Theme.Icon icon() { return Theme.Icon.BOLT; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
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
        a.add(new Widgets.InfoRow("FPS", "", () -> String.valueOf(Mc.fps()), () -> Theme.accentSoft()));
        a.add(new Widgets.InfoRow("Right now", "", Performance::state));
        a.end();

        a.card("Boosts");
        a.add(Walls.handledElsewhere() ? new Widgets.InfoRow(Prefs.Performance.WALL_CULL.label, "", () -> "Another mod does this")
                : Widgets.option(Prefs.Performance.WALL_CULL));
        a.add(Widgets.option(Prefs.Performance.STILL));
        a.add(Widgets.option(Prefs.Performance.FLAT_ITEMS));
        a.add(Widgets.option(Prefs.Performance.FAST_MODELS));
        a.add(Widgets.option(Prefs.Performance.KEEP_TEXT));
        a.add(Widgets.option(Prefs.Performance.MAP_SHEET));
        if (vantix.still.Shaders.there()) a.add(Widgets.option(Prefs.Performance.SHADER_SHADOWS));
        a.add(Widgets.option(Prefs.Performance.PARTICLE_CORES));
        if (vantix.perf.Performance.SCALABLELUX) a.add(Widgets.option(Prefs.Performance.LIGHT_SPREAD));
        if (Mc.NVIDIA_CHOICE) a.add(Widgets.option(Prefs.Performance.NVIDIA_SHARE));
        a.add(Widgets.option(Prefs.Performance.KEEP_HUD));
        a.add(Widgets.option(Prefs.Performance.HUD_RATE));
        a.add(Widgets.option(Prefs.Performance.LOW_DELAY));
        Rows.with(s, a, searching, Prefs.Performance.AUTO_BOOST, Prefs.Performance.AUTO_TARGET);
        a.add(Widgets.option(Prefs.Performance.FIGHT_BOOST));
        a.end();

        a.card("Your own worlds");
        a.add(Widgets.option(Prefs.Performance.KEEP_TIME));
        a.add(Widgets.option(Prefs.Performance.EASE_OFF));
        a.add(Widgets.option(Prefs.Performance.FAR_MOBS));
        a.end();

        b.card("Minecraft's settings");
        for (GameSettings.Row r : GameSettings.frameRows()) b.add(new Widgets.CycleRow(r.name(), r.value(), r.step()));
        b.end();

        b.card("Lower FPS when you don't need it");
        Rows.with(s, b, searching, Prefs.Performance.MENU_FPS, Prefs.Performance.MENU_LIMIT);
        Rows.with(s, b, searching, Prefs.Performance.BACKGROUND_FPS, Prefs.Performance.BACKGROUND_LIMIT);
        Rows.with(s, b, searching, Prefs.Performance.IDLE_FPS, Prefs.Performance.IDLE_MINUTES, Prefs.Performance.IDLE_LIMIT);
        Rows.options(b, Prefs.Performance.MINIMIZED_PAUSE, Prefs.Performance.CLEAN_ON_TABOUT);
        b.end();
        l.join(c);
    }
}
