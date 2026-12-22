package vantage.ui.pages;

import net.minecraft.client.gui.screens.Screen;
import vantage.compat.Mc;
import vantage.tweaks.OldAnimations;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/** 1.7 and 1.8 visuals by Animatium: on or off, its presets, and all of its settings on its own screen. */
final class AnimatiumPage extends Page {
    /** The preset waiting for a second click, because it replaces what the player set. */
    private static int sure = -1;

    @Override public String title() { return "Animatium"; }

    @Override public Theme.Icon icon() { return Theme.Icon.RESET; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Animatium");
        a.add(new Widgets.CycleRow("Old animations", () -> OldAnimations.on() ? "On" : "Off", d -> OldAnimations.set(!OldAnimations.on())));
        a.add(new Widgets.ActionRow("All settings", "", "Open", true, () -> {
            Screen settings = OldAnimations.settings(s);
            if (settings == null) s.toast("Couldn't open Animatium's settings.");
            else Mc.setScreen(settings);
        }));
        a.end();

        b.card("Presets");
        int now = OldAnimations.preset();
        for (int i = 0; i < OldAnimations.PRESETS.length; i++) {
            int index = i;
            b.add(new Widgets.ActionRow(OldAnimations.PRESETS[i], "", sure == i ? "Sure?" : now == i ? "In use" : "Use", false, () -> {
                if (sure != index) {
                    sure = index;
                    s.toast("This replaces your Animatium settings. Click again to use it.");
                } else {
                    sure = -1;
                    s.toast(OldAnimations.usePreset(index) ? "Animatium now looks like " + OldAnimations.PRESETS[index] + "." : "Couldn't use that preset.");
                }
                s.requestRebuild();
            }));
        }
        b.end();
        l.join(a, b);
    }
}
