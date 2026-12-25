package vantage.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import vantage.compat.Mc;
import vantage.config.Prefs;

/**
 * The smooth font Vantage writes in (1.3.15-beta.9): Figtree for text and Lucide for icons, or Minecraft's own font when that is
 * picked. There is one font definition per screen scale (font/ui_4 to ui_32, in quarters of a screen
 * pixel per unit), so letters are made at the size they are shown and
 * stay sharp. Menus and HUD mods each have their own setting.
 */
public final class Face {
    private Face() {}

    private static final int LEAST = 4, MOST = 32;
    private static final Style[] STYLES = new Style[MOST + 1];

    static {
        for (int i = LEAST; i <= MOST; i += i < 16 ? 1 : 2) STYLES[i] = Style.EMPTY.withFont(new FontDescription.Resource(Mc.id("ui_" + i)));
    }

    /** Screen pixels per drawing unit of the screen being laid out: widths are measured with the letters that will be drawn. */
    private static float base = 2;

    static void base(float pixels) { base = pixels; }

    /** Whether text being drawn or measured now is in the smooth font. */
    public static boolean smooth() { return MenuEdits.inHud() ? Prefs.Appearance.HUD_FONT.i() == 1 : Prefs.Appearance.MENU_FONT.i() == 1; }

    static int index(float pixels) {
        int q = Math.max(LEAST, Math.min(MOST, Math.round(pixels * 4)));
        return q > 16 ? q & ~1 : q;
    }

    /** The style that writes in the smooth font, for text drawn at this many screen pixels per unit. */
    public static Style style(float pixels) { return STYLES[index(pixels)]; }

    /** Which letters widths are measured with now; 0 is Minecraft's font. */
    static int measuring() { return smooth() ? index(base) : 0; }

    /** How wide this is, not remembered: {@link Theme#width} is. */
    static int measure(Font f, String s) {
        int m = measuring();
        return m == 0 ? f.width(s) : f.width(Component.literal(s).withStyle(STYLES[m]));
    }
}
