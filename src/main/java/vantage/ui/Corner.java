package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.config.Prefs;

/** A small Overglow logo and name in the bottom right of Minecraft's own screens (2.0.1). Only a picture: clicking it does nothing. */
final class Corner {
    private Corner() {}

    private static final int LOGO = 14, GAP = 5, EDGE = 8;

    private static boolean on(Screen s) {
        if (!Prefs.Appearance.CORNER.on() || vantage.remote.Hub.blockedAll() || s != Mc.screen()) return false;
        if (s instanceof PauseScreen p) return p.showsPauseMenu();
        return s instanceof AbstractContainerScreen || s instanceof SelectWorldScreen || GameScreens.settings(s);
    }

    /** Whether nothing of the screen is in this box. */
    private static boolean free(Screen s, int x, int y, int w, int h) {
        if (s instanceof AbstractContainerScreen && x < s.width / 2 + 100 && y < s.height / 2 + 115) return false;   // the biggest chest
        for (var child : s.children()) {
            if (!(child instanceof AbstractWidget a) || !a.visible) continue;
            if (a instanceof AbstractSelectionList<?> l) {
                if (l.getRowRight() + 12 > x && a.getY() + a.getHeight() > y) return false;
            } else if (a.getX() < x + w && a.getX() + a.getWidth() > x && a.getY() < y + h && a.getY() + a.getHeight() > y) return false;
        }
        return true;
    }

    /** Over the game's dark background, under the screen's own things. */
    static void draw(Gfx g, Screen s) {
        if (!on(s)) return;
        Font f = Minecraft.getInstance().font;
        int lw = Logo.widthFor(LOGO), w = lw + GAP + Theme.width(f, Brand.NAME), x = s.width - EDGE - w, y = s.height - EDGE - LOGO;
        if (!free(s, x - 4, y - 4, w + 4 + EDGE, LOGO + 4 + EDGE)) return;
        Theme.refresh();
        Logo.draw(g, x, y, LOGO, 1f);
        Theme.text(g, f, Brand.NAME, x + lw + GAP, y + (LOGO - 8) / 2 + 1, 0xF0FFFFFF);
    }
}
