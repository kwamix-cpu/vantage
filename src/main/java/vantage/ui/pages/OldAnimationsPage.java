package vantage.ui.pages;

import net.minecraft.client.gui.screens.Screen;
import vantage.compat.Mc;
import vantage.config.Extras.Shake;
import vantage.tweaks.OldAnimations;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/**
 * Old Animations: 1.7 and 1.8 visuals, done by the mod Animatium (the credits name it): on or off, its presets, the switches
 * people use most, and all of its settings on its own screen. The view and hand shake (View shake until 1.3.14-beta.11)
 * are Vantage's own and work whether Old Animations is on or not.
 */
final class OldAnimationsPage extends Page {
    /** The preset waiting for a second click, because it replaces what the player set. */
    private static int sure = -1;

    @Override public String title() { return "Old Animations"; }

    @Override public Theme.Icon icon() { return Theme.Icon.RESET; }

    @Override public String subtitle() { return "1.7 and 1.8 animations, and how much your view and hand shake"; }

    @Override public int shape() { return OldAnimations.on() ? 1 : 0; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Old Animations");
        a.add(new Widgets.SwitchRow("Show old animations", "How Minecraft 1.7 and 1.8 looked", OldAnimations::on, () -> OldAnimations.set(!OldAnimations.on())));
        int now = OldAnimations.preset();
        for (int i = 0; i < OldAnimations.PRESETS.length; i++) {
            int index = i;
            a.add(new Widgets.ActionRow(i == 2 ? "Today's look" : "Like " + OldAnimations.PRESETS[i], "", sure == i ? "Sure?" : now == i ? "In use" : "Use", false, () -> {
                if (sure != index) {
                    sure = index;
                    s.toast("This replaces your Old Animations settings. Click again to use it.");
                } else {
                    sure = -1;
                    s.toast(OldAnimations.usePreset(index) ? "Old Animations now looks like " + OldAnimations.PRESETS[index] + "." : "Couldn't use that preset.");
                }
                s.requestRebuild();
            }));
        }
        a.end();

        b.card("View shake");
        b.add(new Widgets.Chips(Shake.PRESETS, Shake::preset, Shake::use));
        b.options(java.util.List.of(Shake.ALL));
        b.end();

        if (OldAnimations.on()) {
            toggles(a, "Hitting", OldAnimations.HITS);
            toggles(b, "Items", OldAnimations.ITEMS);
            toggles(a, "Moving", OldAnimations.MOVES);
        }
        b.card("Everything else");
        b.add(new Widgets.ActionRow("All settings", "Every old animation, one by one", "Open", true, () -> {
            Screen settings = OldAnimations.settings(s);
            if (settings == null) s.toast("Couldn't open the Old Animations settings.");
            else Mc.setScreen(settings);
        }));
        b.end();
        l.join(a, b);
    }

    private static void toggles(Layout l, String title, OldAnimations.Toggle[] toggles) {
        l.card(title);
        java.util.List<vantage.ui.Widget> rows = new java.util.ArrayList<>();
        for (OldAnimations.Toggle t : toggles) {
            if (OldAnimations.get(t) == null) continue; // the player's own copy of Animatium may not have it
            rows.add(new Widgets.SwitchRow(t.label(), t.description(), () -> Boolean.TRUE.equals(OldAnimations.get(t)), () -> OldAnimations.flip(t)));
        }
        l.cells(rows);
        l.end();
    }
}
