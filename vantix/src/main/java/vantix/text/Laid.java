package vantix.text;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import org.jspecify.annotations.Nullable;
import vantix.config.Prefs;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Text in menus that is the same as before. Menus make new text objects in every frame, so unlike in {@link Words} a text
 * is known by its letters and looks here, and the places of its letters are worked out only the first time.
 */
public final class Laid {
    private Laid() {}

    /** These change letters while they are laid out. */
    private static final boolean LEAVE = FabricLoader.getInstance().isModLoaded("fontrast") || FabricLoader.getInstance().isModLoaded("cosmetica-core");
    private static final int LONGEST = 512, MOST = 4096;
    private static final long TURN = 5_000_000_000L;
    /** Marks a letter that starts a part of the text: a line under it starts a little earlier. */
    private static final int START = 1 << 31;

    /** Texts used lately, and those used before that. What isn't asked for while both take a turn is dropped. */
    private static Map<Text, Font.PreparedText> now = new HashMap<>(), before = new HashMap<>();
    private static long turned;
    private static final Text ASK = new Text();
    static {
        ASK.letters = new int[LONGEST];
        ASK.styles = new Style[64];
        ASK.starts = new int[64];
    }

    static void forget() {
        now.clear();
        before.clear();
    }

    public static Font.PreparedText lay(Font font, FormattedCharSequence text, float x, float y, int color, int back, boolean shadow, boolean empty, Supplier<Font.PreparedText> make) {
        if (!on()) return make.get();
        ASK.clear();
        if (!text.accept(ASK)) return make.get();
        return find(font, x, y, color, back, (shadow ? 1 : 0) | (empty ? 2 : 0), make);
    }

    public static Font.PreparedText lay(Font font, @Nullable String text, float x, float y, int color, int back, boolean shadow, Supplier<Font.PreparedText> make) {
        if (text == null || !on()) return make.get();
        ASK.clear();
        ASK.plain = text;
        ASK.hash = text.hashCode();
        return find(font, x, y, color, back, shadow ? 5 : 4, make);
    }

    private static boolean on() { return !LEAVE && Prefs.Performance.KEEP_TEXT.on() && RenderSystem.isOnRenderThread(); }

    private static Font.PreparedText find(Font font, float x, float y, int color, int back, int how, Supplier<Font.PreparedText> make) {
        Text ask = ASK;
        ask.font = font;
        ask.x = Float.floatToRawIntBits(x);
        ask.y = Float.floatToRawIntBits(y);
        ask.color = color;
        ask.back = back;
        ask.how = how;
        int h = ((((ask.hash * 31 + ask.x) * 31 + ask.y) * 31 + color) * 31 + back) * 31 + how;
        ask.hash = h * 0x9E3779B9;
        Font.PreparedText kept = now.get(ask);
        if (kept != null) return kept;
        kept = before.remove(ask);
        if (kept == null) {
            // scrambled letters are different every time
            if (ask.plain != null && scrambled(ask.plain)) return make.get();
            Text text = ask.copy();
            kept = make.get();
            put(text, kept);
        } else put(ask.copy(), kept);
        return kept;
    }

    private static void put(Text text, Font.PreparedText laid) {
        long time = System.nanoTime();
        if (time - turned > TURN || now.size() >= MOST) {
            turned = time;
            Map<Text, Font.PreparedText> old = before;
            old.clear();
            before = now;
            now = old;
        }
        now.put(text, laid);
    }

    private static boolean scrambled(String s) {
        for (int i = s.indexOf('\u00a7'); i >= 0 && i + 1 < s.length(); i = s.indexOf('\u00a7', i + 1)) if ((s.charAt(i + 1) | 32) == 'k') return true;
        return false;
    }

    /** A text and how it is laid out. */
    private static final class Text implements FormattedCharSink {
        Font font;
        @Nullable String plain;
        int[] letters;
        int length;
        /** Styles, and the letter that each of them starts at. */
        Style[] styles;
        int[] starts;
        int runs;
        int x, y, color, back, how, hash;

        void clear() {
            plain = null;
            length = runs = 0;
            hash = 1;
        }

        @Override public boolean accept(int at, Style style, int c) {
            if (length == LONGEST) return false;
            if (runs == 0 || styles[runs - 1] != style) {
                if (runs == styles.length || style.isObfuscated() || !(style.getFont() instanceof FontDescription.Resource)) return false;
                TextColor color = style.getColor();
                hash = hash * 31 + (color == null ? 7 : color.getValue());
                styles[runs] = style;
                starts[runs++] = length;
            }
            letters[length++] = at == 0 ? c | START : c;
            hash = hash * 31 + c;
            return true;
        }

        Text copy() {
            Text t = new Text();
            t.font = font;
            t.plain = plain;
            t.length = length;
            t.runs = runs;
            if (plain == null) {
                t.letters = Arrays.copyOf(letters, length);
                t.styles = Arrays.copyOf(styles, runs);
                t.starts = Arrays.copyOf(starts, runs);
            }
            t.x = x;
            t.y = y;
            t.color = color;
            t.back = back;
            t.how = how;
            t.hash = hash;
            return t;
        }

        @Override public int hashCode() { return hash; }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Text t) || hash != t.hash || font != t.font || x != t.x || y != t.y || color != t.color || back != t.back || how != t.how) return false;
            if (plain != null) return plain.equals(t.plain);
            if (t.plain != null || length != t.length || runs != t.runs || !Arrays.equals(letters, 0, length, t.letters, 0, length)) return false;
            for (int i = 0; i < runs; i++) if (starts[i] != t.starts[i] || styles[i] != t.styles[i] && !styles[i].equals(t.styles[i])) return false;
            return true;
        }
    }
}
