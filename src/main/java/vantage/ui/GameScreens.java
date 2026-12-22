package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.config.Prefs;

/**
 * Vantage's look for the game menu (Esc) and the server list (1.3.14-beta.3). The screens stay Minecraft's own, so
 * every button works, the ones other mods add too: only their background, buttons and rows are drawn differently.
 */
public final class GameScreens {
    private GameScreens() {}

    private static final int HEADER = 40, PAD = 10;

    public static boolean styled(Object screen) {
        if (screen instanceof PauseScreen p) return p.showsPauseMenu() && Prefs.Appearance.PAUSE_MENU.on();
        return screen instanceof JoinMultiplayerScreen && Prefs.Appearance.SERVER_LIST.on();
    }

    private static boolean styledNow() { return styled(Mc.screen()); }

    /** The screen just made its widgets: its own title gives way to the header drawn in {@link #background}. */
    public static void opened(Screen screen) {
        boolean styled = styled(screen);
        if (!styled && !(screen instanceof JoinMultiplayerScreen)) return;
        for (var child : screen.children()) {
            if (!(child instanceof StringWidget title) || !title.getMessage().equals(screen.getTitle())) continue;
            if (styled) title.visible = false;
            else title.setY(19); // under the "Current Account" line of In-Game Account Switcher
        }
    }

    /** Drawn over the game's blur and dim, under the screen's widgets. */
    public static void background(Gfx g, Screen screen) {
        if (!styled(screen)) return;
        Theme.refresh();
        if (screen instanceof PauseScreen) gameMenu(g, screen);
        else serverList(g, screen);
    }

    private static void gameMenu(Gfx g, Screen screen) {
        // around the buttons in the middle, however many the server or another mod adds
        int left = Integer.MAX_VALUE, top = left, right = 0, bottom = 0, middle = screen.width / 2;
        for (var child : screen.children()) {
            if (!(child instanceof AbstractButton b) || !b.visible) continue;
            if (b.getX() < middle - 110 || b.getX() + b.getWidth() > middle + 110) continue;
            left = Math.min(left, b.getX());
            top = Math.min(top, b.getY());
            right = Math.max(right, b.getX() + b.getWidth());
            bottom = Math.max(bottom, b.getY() + b.getHeight());
        }
        if (right == 0) return;
        left = Math.min(left, middle - 102) - PAD;
        right = Math.max(right, middle + 102) + PAD;
        top = Math.max(2, top - HEADER);
        Theme.frame(g, left, top, right - left, bottom + PAD - top, Theme.overlayFill(), Theme.BORDER);
        header(g, left + PAD, top + 8, "Game Menu");
    }

    private static void serverList(Gfx g, Screen screen) {
        g.fill(0, 0, screen.width, screen.height, Theme.alpha(Prefs.Appearance.GLASS.get(), 0xC8));
        header(g, 10, 5, screen.getTitle().getString());
        g.fill(0, 32, screen.width, 33, Theme.BORDER);
        g.fill(0, screen.height - 60, screen.width, screen.height - 59, Theme.BORDER);
    }

    private static void header(Gfx g, int x, int y, String title) {
        Font font = Minecraft.getInstance().font;
        int size = 22, tx = x + Logo.widthFor(size) + 8;
        Logo.draw(g, x, y, size, 1f);
        Theme.text(g, font, "VANTAGE", tx, y + 2, Theme.accent());
        Theme.text(g, font, title, tx, y + 13, Theme.TEXT);
    }

    /** A button's box in Vantage's look. False leaves it to the game. */
    public static boolean button(Gfx g, AbstractButton b) {
        if (!styledNow()) return false;
        int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
        boolean hot = b.isHoveredOrFocused();
        if (!b.active) Theme.frame(g, x, y, w, h, 0x5A10161F, 0x18FFFFFF);
        else if (primary(b)) {
            int a = hot ? Theme.lighten(Theme.accent()) : Theme.accent();
            Theme.gradientBox(g, x, y, w, h, a, Theme.mix(a, Theme.ACCENT2, 0.35f));
        } else Theme.frame(g, x, y, w, h, hot ? 0xF0243145 : 0xE0161E2A, hot ? Theme.accent() : Theme.BORDER);
        return true;
    }

    /** Back to Game, and Join Server once a server is picked. */
    private static boolean primary(AbstractWidget b) {
        return b.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && ("menu.returnToGame".equals(t.getKey()) || "selectServer.select".equals(t.getKey()));
    }

    /** True while a list is drawn on Vantage's server list, so its own background and lines are left out. */
    public static boolean plainList() { return Mc.screen() instanceof JoinMultiplayerScreen && styledNow(); }

    /** One server's row, under its icon and text. */
    public static void row(Gfx g, int x, int y, int w, int h, boolean selected, boolean hovered) {
        Theme.frame(g, x, y, w, h - 1, selected ? Theme.alpha(Theme.accent(), 0x30) : hovered ? Theme.ROW_HOVER : Theme.ROW,
                selected ? Theme.accent() : hovered ? Theme.BORDER_HOT : Theme.BORDER);
    }
}
