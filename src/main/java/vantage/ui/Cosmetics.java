package vantage.ui;

import vantage.config.Prefs;
import vantage.remote.Remote;

/**
 * Exclusive cosmetics the owner gives to players or unlocks for everyone in a giveaway, from client.json
 * ("cosmetics": {"Name": ["theme:rainbow", "theme:gold"]}, "giveaway": {"items": [...], "until": ms}).
 * The owner always has them all. Themes change the menu's accent.
 */
public final class Cosmetics {
    private Cosmetics() {}

    /** Choice 0 is "Off"; the rest are item names after "theme:". */
    public static final String[] THEME_NAMES = {"Off", "Rainbow", "Gold", "Galaxy", "Ember"};

    /** Every item, as written in client.json, for the Staff page. */
    public static final String[] ITEMS = {"theme:rainbow", "theme:gold", "theme:galaxy", "theme:ember"};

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

    private static long ownedAt;
    private static boolean themeOwned;
    private static int themeChecked = -1;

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
        refresh(t);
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

    private static void refresh(int theme) {
        long now = System.currentTimeMillis();
        if (now - ownedAt < 1000 && theme == themeChecked) return;
        ownedAt = now;
        themeChecked = theme;
        themeOwned = owns("theme:" + THEME_NAMES[theme].toLowerCase());
    }

    private static int wave(int a, int b, long now, long period) {
        float t = (float) (0.5 - 0.5 * Math.cos((now % period) * 2 * Math.PI / period));
        return Theme.mix(a, b, t);
    }
}
