package vantage.ui;

import vantage.config.Prefs;
import vantage.remote.Remote;

/**
 * Exclusive cosmetics the owner gives to players or unlocks for everyone in a giveaway, from client.json
 * ("cosmetics": {"Name": ["theme:rainbow", "crosshair:gold"]}, "giveaway": {"items": [...], "until": ms}).
 * The owner always has them all. Themes change the menu's accent; crosshair colours replace the Default colour.
 */
public final class Cosmetics {
    private Cosmetics() {}

    /** Choice 0 is "Off"; the rest are item names after "theme:". */
    public static final String[] THEME_NAMES = {"Off", "Rainbow", "Gold", "Galaxy", "Ember"};
    public static final String[] CROSSHAIR_NAMES = {"Off", "Rainbow", "Gold", "Ice"};

    /** Every item, as written in client.json, for the Staff page. */
    public static final String[] ITEMS = {"theme:rainbow", "theme:gold", "theme:galaxy", "theme:ember",
            "crosshair:rainbow", "crosshair:gold", "crosshair:ice"};

    public static boolean owns(String item) {
        try {
            return Remote.hasCosmetic(item);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean anyTheme() {
        for (int i = 1; i < THEME_NAMES.length; i++) if (owns("theme:" + THEME_NAMES[i].toLowerCase())) return true;
        return false;
    }

    public static boolean anyCrosshair() {
        for (int i = 1; i < CROSSHAIR_NAMES.length; i++) if (owns("crosshair:" + CROSSHAIR_NAMES[i].toLowerCase())) return true;
        return false;
    }

    private static long ownedAt;
    private static boolean themeOwned, crossOwned;
    private static int themeChecked = -1, crossChecked = -1;

    /** The exclusive theme's accent right now (ARGB), or 0 for your own accent. Asked every frame: ownership is checked once a second. */
    public static int themeAccent() {
        var own = vantage.remote.Live.byId("themes", Prefs.Community.THEME.get());   // one the owner made
        if (own != null) {
            long speed = vantage.remote.Live.num(own, "speed");
            return wave(0xFF000000 | vantage.remote.Live.color(own, "a", 0x22C3E6), 0xFF000000 | vantage.remote.Live.color(own, "b", 0x8B5CF6),
                    System.currentTimeMillis(), speed <= 0 ? 4000 : Math.max(500, Math.min(60_000, speed * 1000)));
        }
        int t = Prefs.Appearance.EXCLUSIVE_THEME.i();
        if (t <= 0 || t >= THEME_NAMES.length) return 0;
        refresh(t, -1);
        if (!themeOwned) return 0;
        long now = System.currentTimeMillis();
        return switch (t) {
            case 1 -> 0xFF000000 | java.awt.Color.HSBtoRGB((now % 8000) / 8000f, 0.6f, 1f);
            case 2 -> wave(0xFFE8BA3A, 0xFFFFE08A, now, 2400);
            case 3 -> wave(0xFF7B5CFF, 0xFF22C3E6, now, 5000);
            case 4 -> wave(0xFFFF5A1F, 0xFFFFB020, now, 1800);
            default -> 0;
        };
    }

    /** The exclusive crosshair colour right now (ARGB), or 0 for your Default colour. */
    public static int crosshairColor() {
        int c = Prefs.Crosshair.EXCLUSIVE_COLOR.i();
        if (c <= 0 || c >= CROSSHAIR_NAMES.length) return 0;
        refresh(-1, c);
        if (!crossOwned) return 0;
        long now = System.currentTimeMillis();
        return switch (c) {
            case 1 -> 0xFF000000 | java.awt.Color.HSBtoRGB((now % 3000) / 3000f, 0.8f, 1f);
            case 2 -> wave(0xFFE8BA3A, 0xFFFFF2B0, now, 1600);
            case 3 -> wave(0xFF9BE7FF, 0xFFFFFFFF, now, 2000);
            default -> 0;
        };
    }

    private static void refresh(int theme, int cross) {
        long now = System.currentTimeMillis();
        if (now - ownedAt < 1000 && (theme < 0 || theme == themeChecked) && (cross < 0 || cross == crossChecked)) return;
        ownedAt = now;
        int t = Prefs.Appearance.EXCLUSIVE_THEME.i(), c = Prefs.Crosshair.EXCLUSIVE_COLOR.i();
        themeChecked = t;
        crossChecked = c;
        themeOwned = t > 0 && t < THEME_NAMES.length && owns("theme:" + THEME_NAMES[t].toLowerCase());
        crossOwned = c > 0 && c < CROSSHAIR_NAMES.length && owns("crosshair:" + CROSSHAIR_NAMES[c].toLowerCase());
    }

    private static int wave(int a, int b, long now, long period) {
        float t = (float) (0.5 - 0.5 * Math.cos((now % period) * 2 * Math.PI / period));
        return Theme.mix(a, b, t);
    }
}
