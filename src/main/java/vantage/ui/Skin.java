package vantage.ui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.config.Prefs;

import java.util.HashMap;
import java.util.Map;

/**
 * Vantage's version of the pictures Minecraft draws its interface with (1.3.14-beta.7): menu widgets on screens with
 * the Vantage look, and, when you turn them on, the in-game HUD and inventories. Asked by name each time the game is
 * about to draw one, so it works on every screen, and other mods' screens too.
 */
public final class Skin {
    private Skin() {}

    private static boolean inventory() { return Prefs.Appearance.INVENTORIES.on() && Mc.screen() instanceof AbstractContainerScreen; }

    private static boolean hud() { return Prefs.Appearance.HUD_LOOK.on(); }

    /** A picture by name at (x, y), w x h. True when Vantage drew it. */
    public static boolean sprite(Gfx g, Identifier id, int x, int y, int w, int h, int color) {
        if (id.getNamespace().equals("ias")) return GameScreens.styledNow() && accounts(g, id.getPath(), x, y, w, h);
        if (!id.getNamespace().equals("minecraft") || w <= 0 || h <= 0) return false;
        String p = id.getPath();
        float a = (color >>> 24) / 255f;
        if (p.startsWith("widget/")) return GameScreens.styledNow() && widget(g, p.substring(7), x, y, w, h, a);
        if (p.startsWith("hud/")) return hud() && hud(g, p.substring(4), x, y, w, h, a);
        if (p.startsWith("tooltip/")) return tooltip(g, p, x, y, w, h);
        if (p.startsWith("boss_bar/")) return hud() && bossBar(g, p.substring(9), x, y, w, h);
        if (p.startsWith("toast/")) {
            if (!hud() || w < 60 || p.equals("toast/recipe") || p.equals("toast/tutorial")) return false; // those two write in dark text
            Theme.frame(g, x + 1, y + 1, w - 2, h - 2, Theme.POPUP, Theme.BORDER_HOT);
            return true;
        }
        if (p.equals("popup/background") || p.equals("social_interactions/background")) {
            if (!GameScreens.styledNow()) return false;
            Theme.overlay(g, x, y, w, h);
            return true;
        }
        if ((p.startsWith("container/") || p.startsWith("recipe_book/")) && inventory()) return inventorySprite(g, p, x, y, w, h, color);
        return false;
    }

    /** In-Game Account Switcher's own button on the server list, and the arrows that sort its accounts. */
    private static boolean accounts(Gfx g, String p, int x, int y, int w, int h) {
        boolean hot = p.endsWith("_focus"), off = p.endsWith("_disabled");
        if (p.startsWith("button_")) {
            Theme.frame(g, x, y, w, h, off ? 0x5A10161F : hot ? 0xF0243145 : 0xE0161E2A, hot ? Theme.accent() : Theme.BORDER);
            Theme.icon(g, Theme.Icon.SWAP, x + w / 2 - 4, y + h / 2 - 4, off ? Theme.DIM : hot ? Theme.TEXT : Theme.accent());
            return true;
        }
        if (!p.startsWith("up_") && !p.startsWith("down_")) return false;
        boolean up = p.startsWith("up_");
        int color = off ? 0x40FFFFFF : hot ? Theme.TEXT : Theme.accent();
        for (int i = 0; i < 5; i++) g.fill(x + 5 - i, y + (up ? 1 + i : 5 - i), x + 6 + i, y + (up ? 2 + i : 6 - i), color);
        return true;
    }

    // ------------------------------------------------------------------ menu widgets

    private static boolean widget(Gfx g, String p, int x, int y, int w, int h, float a) {
        boolean hot = p.endsWith("_highlighted"), off = p.endsWith("_disabled");
        switch (p) {
            case "button", "button_highlighted", "button_disabled" ->
                    Theme.frame(g, x, y, w, h, Theme.fade(off ? 0x5A10161F : hot ? 0xF0243145 : 0xE0161E2A, a), Theme.fade(hot ? Theme.accent() : Theme.BORDER, a));
            case "slider", "slider_highlighted" -> Theme.frame(g, x, y, w, h, 0xE0161E2A, hot ? Theme.accent() : Theme.BORDER);
            case "slider_handle", "slider_handle_highlighted" -> Theme.gradientBox(g, x, y, w, h, Theme.accent(), Theme.accent2());
            case "text_field", "text_field_highlighted" -> Theme.frame(g, x, y, w, h, 0xC0080D14, hot ? Theme.accent() : Theme.BORDER_HOT);
            case "scroller" -> Theme.pill(g, x + 1, y, Math.max(3, w - 3), h, Theme.accent());
            case "scroller_background" -> Theme.pill(g, x + 1, y, Math.max(3, w - 3), h, 0x18FFFFFF);
            case "checkbox", "checkbox_highlighted" -> Theme.frame(g, x, y, w, h, 0xE0161E2A, hot ? Theme.accent() : Theme.BORDER_HOT);
            case "checkbox_selected", "checkbox_selected_highlighted" -> {
                Theme.gradientBox(g, x, y, w, h, hot ? Theme.lighten(Theme.accent()) : Theme.accent(), Theme.accent2());
                int cx = x + w / 2 - 4, cy = y + h / 2;
                for (int i = 0; i < 3; i++) g.fill(cx + i, cy + i - 1, cx + i + 1, cy + i + 1, 0xFFFFFFFF);
                for (int i = 0; i < 5; i++) g.fill(cx + 3 + i, cy - i, cx + 4 + i, cy + 2 - i, 0xFFFFFFFF);
            }
            case "tab", "tab_highlighted" -> { if (hot) Theme.box(g, x + 1, y + 4, w - 2, h - 6, Theme.ROW_HOVER); }
            case "tab_selected", "tab_selected_highlighted" -> g.fill(x + 6, y + h - 3, x + w - 6, y + h - 1, Theme.accent());
            default -> { return false; }
        }
        return true;
    }

    /** The game's tooltip boxes come with 9 px of empty space round them. Items with their own style keep it. */
    private static boolean tooltip(Gfx g, String p, int x, int y, int w, int h) {
        if (!hud() && !(GameScreens.styledNow() && !(Mc.screen() instanceof AbstractContainerScreen))) return false;
        if (p.equals("tooltip/frame")) return true;
        if (!p.equals("tooltip/background")) return false;
        Theme.frame(g, x + 8, y + 8, w - 16, h - 16, 0xF5111923, Theme.BORDER_HOT);
        return true;
    }

    // ------------------------------------------------------------------ the in-game HUD

    private static final int TRACK = 0xA0101722;

    private static boolean hud(Gfx g, String p, int x, int y, int w, int h, float a) {
        if (p.startsWith("heart/")) return heart(g, p.substring(6), x, y, a);
        switch (p) {
            case "hotbar" -> {
                Theme.frame(g, x, y, w, h, Theme.overlayFill(), Theme.BORDER_HOT);
                for (int i = 1; i < 9; i++) g.fill(x + 1 + i * 20, y + 4, x + 2 + i * 20, y + h - 4, 0x14FFFFFF);
            }
            case "hotbar_selection" -> Theme.frame(g, x + 1, y + 1, 22, 22, Theme.alpha(Theme.accent(), 0x38), Theme.accent());
            case "hotbar_offhand_left" -> Theme.frame(g, x, y + 1, 22, 22, Theme.overlayFill(), Theme.BORDER_HOT);
            case "hotbar_offhand_right" -> Theme.frame(g, x + 7, y + 1, 22, 22, Theme.overlayFill(), Theme.BORDER_HOT);
            case "experience_bar_background", "jump_bar_background", "jump_bar_cooldown", "locator_bar_background" -> Theme.pill(g, x, y, w, h, TRACK);
            case "experience_bar_progress", "jump_bar_progress" -> Theme.gradientPill(g, x, y, w, h, Theme.accent(), Theme.accent2());
            case "food_empty", "food_empty_hunger" -> icon(g, FOOD, x, y, 0xC0141C28, a);
            case "food_full" -> icon(g, FOOD_IN, x, y, 0xFFF2A65A, a);
            case "food_half" -> icon(g, FOOD_HALF, x, y, 0xFFF2A65A, a);
            case "food_full_hunger" -> icon(g, FOOD_IN, x, y, 0xFF9CB84A, a);
            case "food_half_hunger" -> icon(g, FOOD_HALF, x, y, 0xFF9CB84A, a);
            case "armor_empty" -> icon(g, ARMOR, x, y, 0xC0141C28, a);
            case "armor_full" -> icon(g, ARMOR_IN, x, y, 0xFFB9C7DB, a);
            case "armor_half" -> { icon(g, ARMOR, x, y, 0xC0141C28, a); icon(g, ARMOR_HALF, x, y, 0xFFB9C7DB, a); }
            case "air" -> icon(g, AIR, x, y, 0xFF5CC8F5, a);
            case "air_bursting" -> icon(g, AIR, x, y, 0x805CC8F5, a);
            case "air_empty" -> icon(g, AIR, x, y, 0x60141C28, a);
            case "effect_background" -> Theme.frame(g, x, y, w, h, Theme.overlayFill(), Theme.BORDER_HOT);
            case "effect_background_ambient" -> Theme.frame(g, x, y, w, h, Theme.overlayFill(), Theme.accent());
            default -> { return false; }
        }
        return true;
    }

    private static boolean heart(Gfx g, String p, int x, int y, float a) {
        boolean blink = p.endsWith("_blinking");
        if (blink) p = p.substring(0, p.length() - 9);
        boolean hardcore = p.contains("hardcore");
        p = p.replace("hardcore_", "").replace("_hardcore", "");
        if (p.equals("container") || p.equals("vehicle_container")) { icon(g, HEART, x, y, blink ? 0xFFFFFFFF : 0xC0141C28, a); return true; }
        boolean half = p.endsWith("half");
        String kind = half ? p.substring(0, p.length() - 4) : p.endsWith("full") ? p.substring(0, p.length() - 4) : null;
        if (kind == null) return false;
        int c = switch (kind) {
            case "poisoned_" -> 0xFF9CCB3B;
            case "withered_" -> 0xFF5B5B68;
            case "absorbing_" -> 0xFFFFC53D;
            case "frozen_" -> 0xFF7DD3FC;
            case "vehicle_" -> 0xFFF97316;
            default -> hardcore ? 0xFFE11D48 : 0xFFFF4D5E;
        };
        icon(g, half ? HEART_HALF : HEART_IN, x, y, blink ? Theme.mix(c, 0xFFFFFFFF, 0.5f) : c, a);
        return true;
    }

    // 9 x 9 shapes: the outline is the dark holder, the inside the coloured part
    private static final String[] HEART = {".###.###.", "#########", "#########", "#########", "#########", ".#######.", "..#####..", "...###...", "....#...."};
    private static final String[] HEART_IN = {".........", "..##.##..", ".#######.", ".#######.", ".#######.", "..#####..", "...###...", "....#....", "........."};
    private static final String[] HEART_HALF = left(HEART_IN, 5);
    private static final String[] FOOD = {"....####.", "...######", "..#######", "..#######", "..######.", ".######..", "#####....", "####.....", ".##......"};
    private static final String[] FOOD_IN = {".........", "....####.", "...#####.", "...#####.", "...####..", "..###....", ".##......", ".##......", "........."};
    private static final String[] FOOD_HALF = right(FOOD_IN, 5);
    private static final String[] ARMOR = {"###...###", "#########", "#########", "#########", ".#######.", ".#######.", ".#######.", ".#######.", "........."};
    private static final String[] ARMOR_IN = {".........", ".##...##.", ".#######.", ".#######.", "..#####..", "..#####..", "..#####..", ".........", "........."};
    private static final String[] ARMOR_HALF = left(ARMOR_IN, 5);
    private static final String[] AIR = {".........", "..####...", ".#....#..", "#..##..#.", "#......#.", "#......#.", ".#....#..", "..####...", "........."};

    private static String[] left(String[] rows, int n) {
        String[] out = new String[rows.length];
        for (int i = 0; i < rows.length; i++) out[i] = rows[i].substring(0, n) + ".".repeat(9 - n);
        return out;
    }

    private static String[] right(String[] rows, int from) {
        String[] out = new String[rows.length];
        for (int i = 0; i < rows.length; i++) out[i] = ".".repeat(from) + rows[i].substring(from);
        return out;
    }

    private static final Map<String[], Identifier> ICONS = new java.util.IdentityHashMap<>();

    private static void icon(Gfx g, String[] rows, int x, int y, int color, float a) {
        Identifier id = ICONS.get(rows);
        if (id == null) {
            int[] px = new int[81];
            for (int i = 0; i < 81; i++) px[i] = rows[i / 9].charAt(i % 9) == '#' ? 0xFFFFFFFF : 0x00FFFFFF;
            ICONS.put(rows, id = Gfx.texture("skin/icon" + ICONS.size(), 9, 9, px));
        }
        g.blit(id, x, y, 9, 9, 0, 0, 9, 9, 9, 9, Theme.fade(color, a));
    }

    private static boolean bossBar(Gfx g, String p, int x, int y, int w, int h) {
        if (p.startsWith("notched")) return false; // the marks over the bar stay
        if (p.endsWith("_background")) { Theme.pill(g, x, y, w, h, TRACK); return true; }
        if (!p.endsWith("_progress")) return false;
        int c = switch (p.substring(0, p.length() - 9)) {
            case "pink" -> 0xFFEC4899;
            case "blue" -> 0xFF22C3E6;
            case "red" -> 0xFFEF4444;
            case "green" -> 0xFF3DDC84;
            case "yellow" -> 0xFFFACC15;
            case "purple" -> 0xFF8B5CF6;
            default -> 0xFFF5F7FA;
        };
        Theme.gradientPill(g, x, y, w, h, c, Theme.mix(c, 0xFF000000, 0.25f));
        return true;
    }

    /** True while the chat or player list is being drawn, whose plain black boxes take the menu's colour. */
    public static boolean tint;

    public static void tint(boolean on) { tint = on && hud(); }

    public static int fill(int color) {
        if (!tint) return color;
        int rgb = color & 0xFFFFFF, a = color >>> 24;
        if (rgb == 0) return Theme.alpha(Prefs.Appearance.GLASS.get(), Math.min(255, a * 5 / 4));
        // the player list's rows: a faint white
        return rgb == 0xFFFFFF && a <= 0x40 ? Theme.alpha(0xBFD6F5, a / 2 + 6) : color;
    }

    /** In-Game Account Switcher draws its pop-ups and their text boxes from plain colours, with a line on each side. */
    public static boolean popup(Gfx g, int x1, int y1, int x2, int y2, int color) {
        if (color != 0xF8202030 && color != 0xFF000000 && color != 0xFFFFFFFF) return false;
        Screen s = Mc.screen();
        if (s == null || !s.getClass().getName().endsWith("PopupScreen") || !GameScreens.styledNow()) return false;
        int w = x2 - x1, h = y2 - y1;
        switch (color) {
            case 0xF8202030 -> { if (h > 2) Theme.overlay(g, x1 - 6, y1 - 7, w + 12, h + 14); }
            case 0xFF000000 -> {
                if (h < 14 || w < 30) return false;
                Theme.frame(g, x1 - 1, y1 - 1, w + 2, h + 2, 0xFF080D14, Theme.accent());
            }
            default -> { return h == 1 && w > 30 || w == 1 && h > 14; }
        }
        return true;
    }

    // ------------------------------------------------------------------ inventories

    /** Text the game writes in dark grey on its light inventories. */
    public static int text(int color) {
        return (color & 0xFFFFFF) == 0x404040 && inventory() ? Theme.TEXT : color;
    }

    /** Whole-screen pictures. Null keeps the game's; {@link #NOTHING} leaves it out. */
    public static Identifier texture(Identifier id) {
        String p = id.getPath();
        if (!p.startsWith("textures/gui/") || !id.getNamespace().equals("minecraft")) return null;
        if (p.endsWith("menu_list_background.png")) return GameScreens.plainList() ? NOTHING : null;
        if (p.endsWith("_separator.png") || p.equals("textures/gui/tab_header_background.png")) return GameScreens.styledNow() ? NOTHING : null;
        if ((p.startsWith("textures/gui/container/") || p.equals("textures/gui/recipe_book.png")) && inventory()) {
            Dark d = dark(id);
            return d == null ? null : d.id;
        }
        return null;
    }

    public static final Identifier NOTHING = Mc.id("skin/nothing");

    private record Dark(Identifier id, int w, int h) {}

    private static final Map<Identifier, Dark> DARK = new HashMap<>();
    private static String packs = "";

    /** A screen opened: throw the darkened pictures away when the resource packs have changed since. */
    static void opened() {
        if (DARK.isEmpty()) return;
        String now = String.join("|", Minecraft.getInstance().getResourcePackRepository().getSelectedIds());
        if (!now.equals(packs)) DARK.clear();
    }

    /** The picture from the game or your resource pack with its greys turned into dark glass, made the first time it's needed. */
    private static Dark dark(Identifier id) {
        if (DARK.containsKey(id)) return DARK.get(id);
        if (DARK.isEmpty()) packs = String.join("|", Minecraft.getInstance().getResourcePackRepository().getSelectedIds());
        Dark d = null;
        try (var in = Minecraft.getInstance().getResourceManager().open(id); NativeImage img = NativeImage.read(in)) {
            int w = img.getWidth(), h = img.getHeight();
            int[] px = new int[w * h];
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) px[y * w + x] = darken(img.getPixel(x, y));
            d = new Dark(Gfx.texture("skin/" + id.getPath().replace('/', '_').replace(".png", ""), w, h, px), w, h);
        } catch (Exception e) {
            // no such picture in this pack: the game draws what it has
        }
        DARK.put(id, d);
        return d;
    }

    static int darken(int argb) {
        int a = argb >>> 24, r = argb >> 16 & 0xFF, gr = argb >> 8 & 0xFF, b = argb & 0xFF;
        if (a == 0) return 0;
        int max = Math.max(r, Math.max(gr, b)), min = Math.min(r, Math.min(gr, b));
        if (max - min > 28) return argb; // arrows, flames and other coloured parts
        int to = max >= 235 ? 0xF02C3A4D : max >= 165 ? 0xEB121A25 : max >= 105 ? 0xF0202C3C : max >= 70 ? 0xF01C2634 : max >= 30 ? 0xF00B1119 : 0xF0324256;
        return Theme.fade(to, a / 255f);
    }

    private static boolean inventorySprite(Gfx g, String p, int x, int y, int w, int h, int color) {
        if (p.startsWith("recipe_book/overlay") || p.contains("effect_background") || p.contains("slot_highlight") || p.contains("bundle/")
                || p.startsWith("container/slot/") || p.contains("progress") || p.contains("error")) return false;
        Dark d = dark(Identifier.withDefaultNamespace("textures/gui/sprites/" + p + ".png"));
        if (d == null || d.w * h != d.h * w) return false; // stretched by its own rules, or animated
        g.blit(d.id, x, y, w, h, 0, 0, d.w, d.h, d.w, d.h, color);
        return true;
    }
}
