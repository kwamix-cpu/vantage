package vantage.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import vantage.compat.Mc;
import vantage.config.Prefs;

import java.util.ArrayList;
import java.util.List;

/**
 * The smooth fonts Overglow writes in (1.3.15-beta.9): Figtree for text and Lucide for icons, one of the ten text fonts added in
 * 2.0.1, or Minecraft's own font when that is picked. There is one font definition per screen scale (font/ui_4 to ui_32, in quarters of a screen
 * pixel per unit), so letters are made at the size they are shown and
 * stay sharp. Menus and HUD mods each have their own setting.
 */
public final class Face {
    private Face() {}

    /** The choices of the font settings, and the file each one's letters are in. The first two are Minecraft's and Figtree. */
    public static final String[] NAMES = {"Minecraft", "Smooth", "Inter", "Roboto", "Open Sans", "Lato", "Montserrat", "Poppins", "Arimo", "Carlito", "Source Sans", "Rubik"};
    static final String[] FILES = {null, "ui", "inter", "roboto", "open_sans", "lato", "montserrat", "poppins", "arimo", "carlito", "source_sans", "rubik"};

    private static final int LEAST = 4, MOST = 32;
    private static final Style[][] STYLES = new Style[FILES.length][MOST + 1];

    static {
        for (int f = 1; f < FILES.length; f++) for (int i = LEAST; i <= MOST; i++)
            STYLES[f][i] = Style.EMPTY.withFont(new FontDescription.Resource(Mc.id(FILES[f] + "_" + size(f, i))));
    }

    /** The size that has a font definition: Figtree has more of them than the text fonts. */
    static int size(int font, int i) {
        if (font == 1) return i > 16 ? i & ~1 : i;
        return i <= 10 ? i : i <= 16 ? i & ~1 : i & ~3;
    }

    /** Screen pixels per drawing unit of the screen being laid out: widths are measured with the letters that will be drawn. */
    private static float base = 2;

    static void base(float pixels) { base = pixels; }

    /** Set while the font picker writes a font's name in that font. */
    private static int instead = -1;

    /** Draws or measures something in this font instead of the picked one. */
    static void with(int font, Runnable r) {
        int was = instead;
        instead = font;
        try {
            r.run();
        } finally {
            instead = was;
        }
    }

    private static int font() { return instead >= 0 ? instead : MenuEdits.inHud() ? Prefs.Appearance.HUD_FONT.i() : Prefs.Appearance.MENU_FONT.i(); }

    /** Whether text being drawn or measured now is in a smooth font. */
    public static boolean smooth() { return font() > 0; }

    static int index(float pixels) {
        int q = Math.max(LEAST, Math.min(MOST, Math.round(pixels * 4)));
        return q > 16 ? q & ~1 : q;
    }

    /** The style that writes in the smooth font, for text drawn at this many screen pixels per unit. */
    public static Style style(float pixels) { return STYLES[Math.max(1, font())][index(pixels)]; }

    /** Which letters widths are measured with now; 0 is Minecraft's font. */
    static int measuring() { return smooth() ? font() * 64 + index(base) : 0; }

    /** How wide this is, not remembered: {@link Theme#width} is. */
    static int measure(Font f, String s) {
        int m = measuring();
        return m == 0 ? f.width(s) : f.width(text(s, STYLES[m / 64][m % 64]));
    }

    /** Letters the ten text fonts all have. Icons, stars and other alphabets come from Figtree and Minecraft. */
    static boolean has(char c) {
        return c >= 0x20 && c < 0x7F || c >= 0xA0 && c <= 0xFF && c != 0xAD
                || "\u2013\u2014\u2018\u2019\u201a\u201c\u201d\u201e\u2022\u2026\u2039\u203a\u20ac\u2122\u2212".indexOf(c) >= 0;
    }

    /** This in that style, with what the font doesn't have in the font that does. */
    public static FormattedText text(String s, Style style) {
        int font = -1, at = 0;
        for (int f = 2; f < STYLES.length && font < 0; f++) for (int i = LEAST; i <= MOST; i++) if (STYLES[f][i] == style) { font = f; at = i; break; }
        if (font < 0) return Component.literal(s).withStyle(style);
        List<FormattedText> parts = new ArrayList<>();
        int from = 0;
        for (int i = 1; i <= s.length(); i++) {
            if (i < s.length() && ours(s, i) == ours(s, from)) continue;
            parts.add(FormattedText.of(s.substring(from, i), ours(s, from) ? style : STYLES[1][at]));
            from = i;
        }
        return FormattedText.composite(parts);
    }

    /** A colour code's letter goes with whatever is around it. */
    private static boolean ours(String s, int i) { return has(s.charAt(i)) || s.charAt(i) == '\u00a7'; }
}
