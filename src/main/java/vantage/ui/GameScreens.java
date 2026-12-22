package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.config.Prefs;

/**
 * Vantage's look for Minecraft's own menus: the game menu and server list since 1.3.14-beta.3, every menu and settings
 * screen since beta.7. The screens stay Minecraft's own, so every button works, the ones other mods add too: only their
 * background, buttons, sliders and rows are drawn differently. Boxes the game draws as pictures are in {@link Skin}.
 */
public final class GameScreens {
    private GameScreens() {}

    private static final int HEADER = 40, PAD = 10;

    /** Does this screen get the Vantage look? Inventories have their own switch; chat and Vantage's screens never do. */
    public static boolean styled(Object o) {
        if (!(o instanceof Screen screen)) return false;
        if (screen instanceof PauseScreen p) return p.showsPauseMenu() && Prefs.Appearance.PAUSE_MENU.on();
        if (screen instanceof JoinMultiplayerScreen) return Prefs.Appearance.SERVER_LIST.on();
        if (screen instanceof AbstractContainerScreen) return Prefs.Appearance.INVENTORIES.on();
        if (screen instanceof ChatScreen || screen instanceof TitleScreen || !Prefs.Appearance.MENUS.on()) return false;
        return !screen.getClass().getName().startsWith("vantage.");
    }

    static boolean styledNow() { return styled(Mc.screen()); }

    /** Screens with their own full picture, or drawn over the world: their buttons change, but no panel goes behind them. */
    private static boolean panel(Screen s) {
        if (s instanceof AbstractContainerScreen || s instanceof DeathScreen) return false;
        String n = s.getClass().getName();
        return !n.endsWith("PopupScreen") && !n.startsWith("net.minecraft.client.gui.screens.inventory.") && !n.startsWith("net.minecraft.client.gui.screens.advancements.");
    }

    // ------------------------------------------------------------------ the panel and its header

    /** The panel behind the screen being drawn, for lines that should stop at its edges. */
    static int panelLeft, panelRight;
    /** The title the header has written, so the game's own is left out. */
    private static Component titleDrawn;
    /** Where the open screen last wrote its own title, for screens that write above their buttons without widgets. */
    private static int titleY = -1;

    /** The screen just made its widgets: its own title gives way to the header drawn in {@link #background}. */
    public static void opened(Screen screen) {
        Skin.opened();
        titleY = -1;
        PauseMenu.opened(screen);
        if (styled(screen) || !(screen instanceof JoinMultiplayerScreen)) return;
        StringWidget title = title(screen);
        if (title != null) title.setY(19); // under the "Current Account" line of In-Game Account Switcher
    }

    /** Vantage's Record button on the game menu. */
    public static void record(net.minecraft.client.gui.components.Button b) { PauseMenu.record(b); }

    private static StringWidget title(Screen screen) {
        for (var child : screen.children())
            if (child instanceof StringWidget t && t.getMessage().equals(screen.getTitle())) return t;
        return null;
    }

    /** Drawn over the game's blur and dim, under the screen's widgets. */
    public static void background(Gfx g, Screen screen) {
        titleDrawn = null;
        panelLeft = 0;
        panelRight = screen.width;
        if (!styled(screen)) return;
        Theme.refresh();
        PauseMenu.arrange(screen);
        if (screen instanceof JoinMultiplayerScreen) serverList(g, screen);
        else if (panel(screen)) menu(g, screen);
    }

    private static void menu(Gfx g, Screen screen) {
        StringWidget title = title(screen);
        int middle = screen.width / 2, left = Integer.MAX_VALUE, top = left, right = 0, bottom = 0, listTop = left, listBottom = 0;
        boolean list = false, tabs = false, scrolls = false, typing = false;
        for (var child : screen.children()) {
            if (child instanceof TabNavigationBar) { tabs = true; continue; }
            if (!(child instanceof AbstractWidget w) || !w.visible || w == title) continue;
            int x1 = w.getX(), x2 = x1 + w.getWidth(), y1 = w.getY(), y2 = y1 + w.getHeight();
            if (w instanceof AbstractSelectionList<?> l) {
                x1 = l.getRowLeft() - 4;
                x2 = l.getRowRight() + 18;
                list = true;
            } else if (w instanceof AbstractScrollArea) scrolls = true;
            else if (x2 < middle - 60 || x1 > middle + 60) continue; // a button another mod put in a corner
            if (w instanceof net.minecraft.client.gui.components.EditBox) typing = true;
            if (list || scrolls) {
                listTop = Math.min(listTop, y1);
                listBottom = Math.max(listBottom, y2);
            }
            left = Math.min(left, x1);
            top = Math.min(top, y1);
            right = Math.max(right, x2);
            bottom = Math.max(bottom, y2);
        }
        if (right == 0) return;
        // the same margin on both sides, and never narrower than the header needs
        Font font = Minecraft.getInstance().font;
        String name = screen instanceof PauseScreen ? "Game Menu" : screen.getTitle().getString();
        int half = Math.max(102, Math.max(middle - left, right - middle)) + PAD;
        half = Math.min(half, middle - 2);
        left = middle - half;
        right = middle + half;
        // a screen that writes its own title: a form gets the header, a message gets a panel around all its text
        boolean form = title == null && typing && titleY >= 0, message = title == null && !typing && titleY >= 0 && titleY < top;
        if (message) {
            half = Math.max(half, middle - 20);
            left = middle - half;
            right = middle + half;
        }
        boolean full = tabs || (list || scrolls) && listBottom - listTop > screen.height / 3;
        int y, end;
        if (full) {
            y = tabs ? 24 : titleY >= 0 && titleY < 6 ? -2 : 3; // the account list writes its title at the very top
            end = screen.height - 3;
        } else {
            y = Math.max(2, message ? titleY - PAD : top - (form ? HEADER + 14 : title == null && !(screen instanceof PauseScreen) ? PAD : HEADER));
            end = Math.min(screen.height - 2, bottom + PAD);
        }
        panelLeft = left + 1;
        panelRight = right - 1;
        Theme.glass(g, left, y, right - left, end - y, 0);
        Theme.frame(g, left, y, right - left, end - y, Theme.overlayFill(), Theme.BORDER);
        if (tabs || name.isBlank() || title == null && !full && !form && !(screen instanceof PauseScreen)) return;
        // room for the logo and two lines beside whatever sits in the header, or the title alone where the game puts it
        int hx = left + PAD, hy = y + (full ? 3 : 7), hw = Logo.widthFor(22) + 8 + Theme.width(font, name);
        boolean room = hx + hw <= right - PAD && hy + 24 <= Math.min(listTop, screen.height);
        for (var child : screen.children())
            if (child instanceof AbstractWidget w && w != title && w.visible && !(w instanceof AbstractScrollArea)
                    && w.getX() < hx + hw + 4 && w.getX() + w.getWidth() > hx && w.getY() < hy + 24 && w.getY() + w.getHeight() > hy) room = false;
        if (title != null) title.visible = !room;
        if (!room) return;
        header(g, hx, hy, name);
        titleDrawn = screen.getTitle();
        if (!full) g.fill(left + PAD, y + HEADER - 7, right - PAD, y + HEADER - 6, Theme.LINE);
    }

    private static void serverList(Gfx g, Screen screen) {
        StringWidget title = title(screen);
        if (title != null) title.visible = false;
        titleDrawn = screen.getTitle();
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

    /** Some screens write their title themselves instead of with a widget: true to leave it out, the header has it. */
    public static boolean titleShown(Component text, int y) {
        Screen s = Mc.screen();
        if (s != null && text.equals(s.getTitle())) titleY = y;
        return titleDrawn != null && text.equals(titleDrawn);
    }

    // ------------------------------------------------------------------ buttons, switches and sliders

    /** The widget whose label {@link #button} has already written, so the game's own is left out once. */
    private static Object labelled;

    public static boolean skipLabel(Object widget) {
        if (labelled != widget) return false;
        labelled = null;
        return true;
    }

    /** A button's box in Vantage's look, with the label too for settings. False leaves it to the game. */
    public static boolean button(Gfx g, AbstractButton b) {
        labelled = null;
        if (!styledNow()) return false;
        int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
        boolean hot = b.isHoveredOrFocused();
        String key = key(b.getMessage());
        if (!b.active) Theme.frame(g, x, y, w, h, 0x5A10161F, 0x18FFFFFF);
        else if (PRIMARY.contains(key) || key.equals("selectWorld.create") && !(Mc.screen() instanceof SelectWorldScreen)) {
            int a = hot ? Theme.lighten(Theme.accent()) : Theme.accent();
            Theme.gradientBox(g, x, y, w, h, a, Theme.mix(a, Theme.ACCENT2, 0.6f));
        } else if (DANGER.contains(key)) Theme.frame(g, x, y, w, h, hot ? 0xE05A1F2A : 0xC03A1620, hot ? Theme.BAD : Theme.alpha(Theme.BAD, 0x70));
        else Theme.frame(g, x, y, w, h, hot ? 0xF0243145 : 0xE0161E2A, hot ? Theme.accent() : Theme.BORDER);
        if (b instanceof CycleButton<?> c && w >= 80) setting(g, b, c.getValue());
        else if (Mc.screen() instanceof OptionsScreen && ICONS.containsKey(key)) {
            Font f = Minecraft.getInstance().font;
            int col = b.active ? Theme.TEXT : Theme.DIM;
            Theme.icon(g, ICONS.get(key), x + 8, y + (h - 8) / 2, b.active ? Theme.LABEL : Theme.DIM);
            Theme.text(g, f, Theme.fit(f, b.getMessage().getString(), w - 28), x + 21, y + (h - 8) / 2, col);
            labelled = b;
        }
        return true;
    }

    /** A button of In-Game Account Switcher's pop-ups: green ones log in or add, red ones remove. */
    public static boolean popupButton(Gfx g, AbstractButton b, float red, float green) {
        if (!styledNow()) return false;
        int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
        boolean hot = b.isHoveredOrFocused() && b.active;
        if (!b.active) Theme.frame(g, x, y, w, h, 0x5A10161F, 0x18FFFFFF);
        else if (green > red) Theme.gradientBox(g, x, y, w, h, hot ? Theme.lighten(Theme.accent()) : Theme.accent(), Theme.mix(Theme.accent(), Theme.ACCENT2, 0.6f));
        else if (red > green && !(b.getMessage().equals(Component.translatable("ias.add.offline"))))
            Theme.frame(g, x, y, w, h, hot ? 0xE05A1F2A : 0xC03A1620, hot ? Theme.BAD : Theme.alpha(Theme.BAD, 0x70));
        else Theme.frame(g, x, y, w, h, hot ? 0xF0243145 : 0xE0161E2A, hot ? Theme.accent() : Theme.BORDER);
        Font f = Minecraft.getInstance().font;
        Theme.centered(g, f, Theme.fit(f, b.getMessage().getString(), w - 8), x + w / 2, y + (h - 8) / 2, b.active ? Theme.TEXT : Theme.DIM);
        return true;
    }

    /** "Name: value" with the name on the left, and a switch or the value in a chip on the right. */
    private static void setting(Gfx g, AbstractButton b, Object value) {
        String text = b.getMessage().getString();
        int cut = split(text);
        if (cut < 0) return;
        Font f = Minecraft.getInstance().font;
        int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight(), ty = y + (h - 8) / 2;
        String name = text.substring(0, cut), v = text.substring(cut + 1).trim();
        int room;
        if (value instanceof Boolean on) {
            int sx = x + w - 28, sy = y + (h - 10) / 2;
            if (on && b.active) Theme.gradientPill(g, sx, sy, 20, 10, Theme.accent(), Theme.accent2());
            else Theme.pill(g, sx, sy, 20, 10, Theme.OFF);
            Theme.pill(g, on ? sx + 11 : sx + 1, sy + 1, 8, 8, on && b.active ? 0xFFFFFFFF : Theme.LABEL);
            room = w - 42;
        } else {
            v = Theme.fit(f, v, Math.max(w / 3, w - 28 - Theme.width(f, name)));
            int vw = Theme.width(f, v);
            Theme.frame(g, x + w - vw - 14, y + 3, vw + 10, h - 6, Theme.alpha(0xFFFFFF, 0x12), Theme.BORDER);
            Theme.text(g, f, v, x + w - vw - 9, ty, b.active ? Theme.TEXT : Theme.DIM);
            room = w - vw - 26;
        }
        Theme.text(g, f, Theme.fit(f, name, room), x + 8, ty, b.active ? Theme.TEXT : Theme.DIM);
        labelled = b;
    }

    /** Where the name ends and the value starts in "Name: value", or -1. */
    private static int split(String text) {
        int i = text.indexOf(": ");
        return i > 0 ? i : text.indexOf('\uFF1A');
    }

    private static final int TRACK = 52;

    /** A slider: its name, its value in the accent colour and a thin track. False leaves it to the game. */
    public static boolean slider(Gfx g, AbstractSliderButton s, double value) {
        if (!styledNow()) return false;
        Font f = Minecraft.getInstance().font;
        int x = s.getX(), y = s.getY(), w = s.getWidth(), h = s.getHeight();
        boolean hot = s.isHoveredOrFocused();
        Theme.frame(g, x, y, w, h, hot && s.active ? 0xF0243145 : 0xE0161E2A, hot && s.active ? Theme.accent() : Theme.BORDER);
        String text = s.getMessage().getString();
        int cut = split(text), ty = y + (h - 8) / 2;
        String name = cut < 0 ? "" : text.substring(0, cut), v = cut < 0 ? text : text.substring(cut + 1).trim();
        int col = s.active ? Theme.TEXT : Theme.DIM, vcol = s.active ? Theme.accentSoft() : Theme.DIM;
        int[] t = track(s);
        if (t[2] == 0) {
            int room = t[0] - x - 14;
            v = Theme.fit(f, v, name.isEmpty() ? room : Math.max(room / 2, room - 4 - Theme.width(f, name)));
            int vw = Theme.width(f, v);
            if (name.isEmpty()) Theme.text(g, f, v, x + 8, ty, col);
            else {
                Theme.text(g, f, Theme.fit(f, name, room - vw - 4), x + 8, ty, col);
                Theme.right(g, f, v, t[0] - 6, ty, vcol);
            }
        } else {
            ty = y + Math.max(1, (h - 12) / 2);
            if (name.isEmpty()) Theme.centered(g, f, Theme.fit(f, v, w - 8), x + w / 2, ty, col);
            else {
                v = Theme.fit(f, v, Math.max(w / 3, w - 20 - Theme.width(f, name)));
                Theme.text(g, f, Theme.fit(f, name, w - 20 - Theme.width(f, v)), x + 8, ty, col);
                Theme.right(g, f, v, x + w - 8, ty, vcol);
            }
        }
        int cy = t[2] == 0 ? y + h / 2 : y + h - 5, at = (int) Math.round(value * t[1]);
        Theme.pill(g, t[0], cy - 1, t[1], 3, 0x30FFFFFF);
        if (s.active && at > 1) Theme.gradientPill(g, t[0], cy - 1, at, 3, Theme.accent(), Theme.accent2());
        Theme.pill(g, t[0] + at - 3, cy - 3, 7, 7, s.active ? 0xFFFFFFFF : Theme.DIM);
        return true;
    }

    /**
     * The track's left edge and length, then 1 when it runs along the bottom because the name leaves no room beside it.
     * Never goes by the value, which changes while you drag.
     */
    private static int[] track(AbstractSliderButton s) {
        int w = s.getWidth();
        String text = s.getMessage().getString();
        int cut = split(text), name = cut < 0 ? 0 : Theme.width(Minecraft.getInstance().font, text.substring(0, cut));
        if (w < 130 || name + 62 > w - Math.max(TRACK, w / 3) - 9) return new int[]{s.getX() + 7, w - 14, 1};
        int len = Math.max(TRACK, w / 3);
        return new int[]{s.getX() + w - len - 9, len, 0};
    }

    /** The game reads the mouse over the whole slider; ours only moves along the track. */
    public static double sliderValue(AbstractSliderButton s, double game) {
        if (!styledNow()) return game;
        double mouse = game * (s.getWidth() - 8) + s.getX() + 4;
        int[] t = track(s);
        return (mouse - t[0]) / t[1];
    }

    private static String key(Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    /** What most people came to the screen to press. */
    private static final java.util.Set<String> PRIMARY = java.util.Set.of("menu.returnToGame", "selectServer.select", "gui.done",
            "gui.continue", "gui.proceed", "gui.ok", "addServer.add", "selectWorld.select", "ias.accounts.login");

    /** Buttons that leave the world. */
    private static final java.util.Set<String> DANGER = java.util.Set.of("menu.disconnect", "menu.returnToMenu");

    private static final java.util.Map<String, Theme.Icon> ICONS = java.util.Map.ofEntries(
            java.util.Map.entry("options.online", Theme.Icon.SIGNAL), java.util.Map.entry("options.skinCustomisation", Theme.Icon.PEOPLE),
            java.util.Map.entry("options.sounds", Theme.Icon.NOTE), java.util.Map.entry("options.video", Theme.Icon.HUD),
            java.util.Map.entry("options.controls", Theme.Icon.KEYS), java.util.Map.entry("options.language", Theme.Icon.GLOBE),
            java.util.Map.entry("options.chat", Theme.Icon.CHAT), java.util.Map.entry("options.resourcepack", Theme.Icon.MAP),
            java.util.Map.entry("options.accessibility", Theme.Icon.EYE), java.util.Map.entry("options.telemetry", Theme.Icon.SIGNAL),
            java.util.Map.entry("options.credits_and_attribution", Theme.Icon.PAGE), java.util.Map.entry("menu.playerReporting", Theme.Icon.SHIELD),
            java.util.Map.entry("menu.worldOptions", Theme.Icon.GEAR), java.util.Map.entry("options.worldOptions.button", Theme.Icon.GEAR));

    // ------------------------------------------------------------------ lists

    /** True while a list is drawn on a screen with Vantage's look, so its own background and lines are left out. */
    public static boolean plainList() { return styledNow(); }

    /** Rows you pick (worlds, servers, languages, packs) are cards; rows of settings aren't. */
    public static boolean cards(Object list) { return list instanceof ObjectSelectionList; }

    /** One row of a list, under its icon and text. Low rows only show when picked or under the mouse. */
    public static void row(Gfx g, int x, int y, int w, int h, boolean selected, boolean hovered) {
        if (h < 24 && !selected && !hovered) return;
        Theme.frame(g, x, y, w, h - 1, selected ? Theme.alpha(Theme.accent(), 0x30) : hovered ? Theme.ROW_HOVER : Theme.ROW,
                selected ? Theme.accent() : hovered ? Theme.BORDER_HOT : Theme.BORDER);
    }
}
