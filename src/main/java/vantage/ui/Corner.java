package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.compat.Hooks;
import vantage.compat.Mc;
import vantage.config.Prefs;
import vantage.remote.Updater;

/** Overglow's logo, name and version in the bottom right of Minecraft's own screens (2.0.1). Clicking it opens the menu. */
final class Corner {
    private Corner() {}

    private static final int LOGO = 36, RIGHT = 20, BOTTOM = 17;

    /** Takes the clicks; {@link #draw} draws it. */
    private static Button button;

    static boolean is(Object w) { return w != null && w == button; }

    private static boolean on(Screen s) {
        if (!Prefs.Appearance.CORNER.on() || vantage.remote.Hub.blockedAll()) return false;
        if (s instanceof PauseScreen p) return p.showsPauseMenu();
        return s instanceof AbstractContainerScreen || s instanceof JoinMultiplayerScreen || s instanceof SelectWorldScreen || GameScreens.settings(s);
    }

    static void opened(Screen s) {
        if (s != Mc.screen()) return;   // the inventory opens the creative one while it opens itself
        button = null;
        if (on(s)) Hooks.addButton(s, button = Button.builder(Component.literal(Brand.NAME), b -> Mc.setScreen(new MenuScreen(Minecraft.getInstance().level == null || s instanceof PauseScreen ? s : null))).bounds(0, 0, 1, 1).build());
    }

    private static String line() {
        String is = switch (Updater.state()) {
            case UP_TO_DATE -> "Up to date";
            case AVAILABLE, DOWNLOADING -> "Update coming";
            case READY -> "Update ready";
            default -> "";
        };
        return Mc.minecraftVersion() + "  v" + Vantage.VERSION.split("\\+")[0] + (is.isEmpty() ? "" : "  " + is);
    }

    /** Whether nothing of the screen is in this box. */
    private static boolean free(Screen s, int x, int y, int w, int h) {
        if (s instanceof AbstractContainerScreen) {
            int half = s.width / 2 + 100, low = s.height / 2 + 115;   // the biggest chest
            if (x < half && y < low) return false;
        }
        for (var child : s.children()) {
            if (!(child instanceof AbstractWidget a) || a == button || !a.visible) continue;
            if (a instanceof net.minecraft.client.gui.components.AbstractSelectionList<?> l) {
                if (l.getRowRight() + 12 > x && a.getY() + a.getHeight() > y) return false;
            } else if (a.getX() < x + w && a.getX() + a.getWidth() > x && a.getY() < y + h && a.getY() + a.getHeight() > y) return false;
        }
        return true;
    }

    /** Over the game's dark background, under the screen's own things. */
    static void draw(Gfx g, Screen s) {
        if (button == null || !s.children().contains(button)) return;
        if (!on(s)) { button.visible = false; return; }
        Theme.refresh();
        Font f = Minecraft.getInstance().font;
        String name = Brand.NAME, line = line();
        int lw = Logo.widthFor(LOGO), words = Math.max(Math.round(Theme.width(f, name) * 1.5f), Theme.width(f, line));
        int top = s.height - BOTTOM - LOGO, lx = s.width - RIGHT - lw, x = lx - 10 - words;
        boolean all = free(s, x - 6, top - 4, words + lw + 16 + RIGHT, LOGO + 8), room = all || free(s, lx - 4, top - 4, lw + 8, LOGO + 8);
        button.visible = room;
        if (!room) return;
        int bx = all ? x - 6 : lx - 4;
        button.setX(bx);
        button.setY(top - 4);
        button.setWidth(s.width - RIGHT + 6 - bx);
        button.setHeight(LOGO + 8);
        boolean hot = button.isHoveredOrFocused();
        SceneArt.corner(g, s.width, s.height, Math.min(450, s.width), Math.min(210, s.height), hot ? 1 : 0.8f);
        SceneArt.line(g, Math.max(0, s.width - 380), s.height - 2, Math.min(380, s.width), 2);
        Logo.draw(g, lx, top, LOGO, 1f);
        if (!all) return;
        int right = lx - 10;
        g.push();
        g.translate(right - Theme.width(f, name) * 1.5f, top + 6);
        g.scale(1.5f, 1.5f);
        Theme.text(g, f, name, 0, 0, hot ? 0xFFFFFFFF : 0xF0FFFFFF);
        g.pop();
        Theme.right(g, f, line, right, top + 23, hot ? 0xE0FFFFFF : 0xB0FFFFFF);
    }
}
