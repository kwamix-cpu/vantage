package vantage.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.resources.Identifier;
import vantage.compat.Gfx;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Our own fifteen emojis, sent in chats as words like ":fire:" (2.0.1). */
public final class Emoji {
    private Emoji() {}

    private static final String[][] ALL = {
            {"smile", ".yyyyyy.", "yyyyyyyy", "ykyyyyky", "yyyyyyyy", "ykyyyyky", "yykkkkyy", "yyyyyyyy", ".yyyyyy."},
            {"lol", ".yyyyyy.", "yyyyyyyy", "bkyyyykb", "bbyyyybb", "ykkkkkky", "ykwwwwky", "yykkkkyy", ".yyyyyy."},
            {"cool", ".yyyyyy.", "yyyyyyyy", "kkkkkkkk", "ykkyykky", "yyyyyyyy", "ykyyyyky", "yykkkkyy", ".yyyyyy."},
            {"sad", ".yyyyyy.", "yyyyyyyy", "ykyyyyky", "yyyyyyyb", "yykkkkyb", "ykyyyyky", "yyyyyyyy", ".yyyyyy."},
            {"mad", ".rrrrrr.", "rkrrrrkr", "rrkrrkrr", "rrrrrrrr", "rrkkkkrr", "rkrrrrkr", "rrrrrrrr", ".rrrrrr."},
            {"heart", ".rr..rr.", "rwrrrrrr", "rrrrrrrr", "rrrrrrrr", ".rrrrrr.", "..rrrr..", "...rr...", "........"},
            {"fire", "...r....", "...rr...", "..rrr.r.", ".rroorrr", ".rroyorr", ".royyoor", ".royyor.", "..oyyo.."},
            {"skull", ".wwwwww.", "wwwwwwww", "wkkwwkkw", "wkkwwkkw", "wwwkkwww", ".wwwwww.", ".wkwwkw.", "........"},
            {"star", "...y....", "...yy...", "yyyyyyyy", ".yyyyyy.", "..yyyy..", ".yyyyyy.", ".yy..yy.", "........"},
            {"up", "...oo...", "...oo...", "..ooo...", "ooooooo.", "oooooooo", "ooooooo.", "oooooo..", "........"},
            {"gg", "gggggggg", "gwwggwwg", "gwgggwgg", "gwgwgwgw", "gwwwgwww", "gggggggg", "gggggggg", "........"},
            {"crown", "........", "y..yy..y", "yy.yy.yy", "yyyyyyyy", "yryyyyby", "yyyyyyyy", "oooooooo", "........"},
            {"sword", "......cc", ".....ccc", "....ccc.", "n..ccc..", "nnccc...", ".nnc....", "nnnn....", "nn..n..."},
            {"creeper", "gggggggg", "gggggggg", "gkkggkkg", "gkkggkkg", "gggkkggg", "ggkkkkgg", "ggkkkkgg", "ggkggkgg"},
            {"gem", "........", ".cccccc.", "cwccccbc", "cccccccb", ".ccccbb.", "..cccb..", "...cb...", "........"}};
    private static final String LETTERS = "ykwbrogcn";
    private static final int[] COLORS = {0xFFFFD84D, 0xFF4A2F10, 0xFFFFFFFF, 0xFF5AB8FF, 0xFFF0485A, 0xFFFF9A3D, 0xFF4CC15A, 0xFF6FE8EC, 0xFF8A5A2B};

    static final int COUNT = ALL.length;
    /** In a line of text. */
    private static final int INLINE = 10;
    private static final Pattern WORD = Pattern.compile(":([a-z]{2,8}):");
    private static Identifier sheet;

    static String code(int i) { return ":" + ALL[i][0] + ":"; }

    static int find(String name) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i][0].equals(name)) return i;
        return -1;
    }

    static void draw(Gfx g, int i, int x, int y, int size) {
        if (sheet == null) {
            int[] px = new int[COUNT * 8 * 8];
            for (int e = 0; e < COUNT; e++) for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) {
                char k = ALL[e][r + 1].charAt(c);
                if (k != '.') px[r * COUNT * 8 + e * 8 + c] = COLORS[LETTERS.indexOf(k)];
            }
            sheet = Gfx.texture("emoji", COUNT * 8, 8, px);
        }
        g.blit(sheet, x, y, size, size, i * 8, 0, 8, 8, COUNT * 8, 8, 0xFFFFFFFF);
    }

    /** A piece of a line: words, or an emoji. */
    record Bit(String text, int emoji) {}

    /** The words and emojis of a text, in order. */
    static List<Bit> split(String s) {
        List<Bit> out = new ArrayList<>();
        var m = WORD.matcher(s);
        int at = 0;
        while (m.find()) {
            int e = find(m.group(1));
            if (e < 0) continue;
            if (m.start() > at) out.add(new Bit(s.substring(at, m.start()), -1));
            out.add(new Bit("", e));
            at = m.end();
        }
        if (at < s.length()) out.add(new Bit(s.substring(at), -1));
        return out;
    }

    /** The emojis when a message is nothing else, and not more than six of them; else null. */
    static List<Integer> only(String s) {
        List<Integer> out = new ArrayList<>();
        for (Bit b : split(s)) if (b.emoji >= 0) out.add(b.emoji); else if (!b.text.isBlank()) return null;
        return out.isEmpty() || out.size() > 6 ? null : out;
    }

    static int width(Font f, List<Bit> line) {
        int w = 0;
        for (Bit b : line) w += b.emoji >= 0 ? INLINE : Theme.width(f, b.text);
        return w;
    }

    static void line(Gfx g, Font f, List<Bit> line, int x, int y, int color, boolean flat) {
        for (Bit b : line) {
            if (b.emoji >= 0) {
                draw(g, b.emoji, x + 1, y, 8);
                x += INLINE;
            } else {
                if (flat) Theme.textFlat(g, f, b.text, x, y, color); else Theme.text(g, f, b.text, x, y, color);
                x += Theme.width(f, b.text);
            }
        }
    }

    private record Key(String text, int w, int font) {}

    private static final Map<Key, List<List<Bit>>> WRAPS = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, List<List<Bit>>> e) { return size() > 300; }
    };

    /** The text in lines no wider than this. */
    static List<List<Bit>> wrap(Font f, String s, int maxW) {
        Key k = new Key(s, maxW, Theme.width(f, "Overglow mw"));   // another font is another width
        List<List<Bit>> had = WRAPS.get(k);
        if (had != null) return had;
        List<List<Bit>> out = new ArrayList<>();
        List<Bit> line = new ArrayList<>();
        int w = 0;
        for (Bit b : split(s)) {
            if (b.emoji >= 0) {
                if (w + INLINE > maxW && w > 0) { out.add(line); line = new ArrayList<>(); w = 0; }
                line.add(b);
                w += INLINE;
                continue;
            }
            for (String word : b.text.split("(?<= )")) {
                while (!word.isEmpty()) {
                    int ww = Theme.width(f, word.stripTrailing());
                    if (w + ww <= maxW) {
                        add(line, word);
                        w += Theme.width(f, word);
                        break;
                    }
                    if (w > 0) { out.add(line); line = new ArrayList<>(); w = 0; continue; }
                    int n = word.length();   // one word wider than a line
                    while (n > 1 && Theme.width(f, word.substring(0, n)) > maxW) n--;
                    add(line, word.substring(0, n));
                    out.add(line);
                    line = new ArrayList<>();
                    word = word.substring(n);
                }
            }
        }
        if (!line.isEmpty() || out.isEmpty()) out.add(line);
        WRAPS.put(k, out);
        return out;
    }

    private static void add(List<Bit> line, String word) {
        int last = line.size() - 1;
        if (last >= 0 && line.get(last).emoji < 0) line.set(last, new Bit(line.get(last).text + word, -1));
        else line.add(new Bit(word, -1));
    }
}
