package vantage.badge;

import com.google.gson.JsonObject;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import vantage.compat.Gfx;
import vantage.remote.Live;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Vantage capes: drawn from the colours, pattern, symbol and edge the owner picked, worn over the game's own on Vantage players. */
public final class Capes {
    private Capes() {}

    public static final String[] STYLES = {"Plain", "Fade", "Stripes", "Diagonal", "Checks", "Border", "Half", "Logo",
            "Columns", "Side fade", "Three bands", "Three fade", "Zigzag", "Waves", "Dots", "Diamonds", "Bricks", "Cross", "Rays", "Camo"};
    /** The patterns that use the third colour. */
    public static final java.util.Set<String> THREE = java.util.Set.of("Three bands", "Three fade", "Camo");
    /** The patterns that repeat, so their size can be changed. */
    public static final java.util.Set<String> SIZED = java.util.Set.of("Stripes", "Diagonal", "Checks", "Columns", "Zigzag", "Waves", "Dots", "Diamonds", "Bricks", "Camo");

    private static final Map<String, String[]> SYMBOLS = new java.util.LinkedHashMap<>();
    static {
        SYMBOLS.put("Vantage", new String[]{"##....##", "##....##", ".##..##.", ".##..##.", "..####..", "..####..", "...##...", "........"});
        SYMBOLS.put("Star", new String[]{"...##...", "...##...", "########", ".######.", "..####..", ".######.", ".##..##.", "........"});
        SYMBOLS.put("Heart", new String[]{".##..##.", "########", "########", "########", ".######.", "..####..", "...##...", "........"});
        SYMBOLS.put("Crown", new String[]{"........", "#..##..#", "#..##..#", "##.##.##", "########", "########", "########", "........"});
        SYMBOLS.put("Sword", new String[]{"......##", ".....###", "....###.", "#..###..", "##.##...", ".###....", ".###....", "##.##..."});
        SYMBOLS.put("Shield", new String[]{"########", "########", "########", "########", ".######.", "..####..", "...##...", "........"});
        SYMBOLS.put("Lightning", new String[]{"....###.", "...###..", "..###...", ".######.", "....##..", "...##...", "..##....", ".#......"});
        SYMBOLS.put("Skull", new String[]{".######.", "########", "#..##..#", "#..##..#", "########", ".##..##.", ".######.", ".#.##.#."});
        SYMBOLS.put("Flame", new String[]{"...#....", "...##...", "..###.#.", ".######.", "########", "###..###", "##....##", ".##..##."});
        SYMBOLS.put("Moon", new String[]{"..####..", ".###....", "###.....", "###.....", "###.....", "###....#", ".######.", "..####.."});
        SYMBOLS.put("Diamond", new String[]{"...##...", "..####..", ".######.", "########", "########", ".######.", "..####..", "...##..."});
        SYMBOLS.put("Snowflake", new String[]{"#..##..#", ".#.##.#.", "..####..", "########", "########", "..####..", ".#.##.#.", "#..##..#"});
        SYMBOLS.put("Creeper", new String[]{"........", ".##..##.", ".##..##.", "...##...", "..####..", "..####..", "..#..#..", "........"});
    }

    /** "None" and every symbol. */
    public static String[] symbols() {
        java.util.List<String> l = new java.util.ArrayList<>(java.util.List.of("None"));
        l.addAll(SYMBOLS.keySet());
        return l.toArray(new String[0]);
    }

    /** How many dots of the picture one pixel of the game's cape has, so slopes and symbols are smooth. */
    public static final int S = 4;
    private record Worn(PlayerSkin from, Identifier tex, PlayerSkin skin) {}

    private static final Map<UUID, Worn> WORN = new HashMap<>();
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    /** The player's skin with their Vantage cape on it, or the skin as it was. Render thread. */
    public static PlayerSkin wear(UUID id, PlayerSkin skin) {
        JsonObject c = skin == null ? null : Live.cape(id);
        if (c == null) return skin;
        Identifier tex = texture(c);
        Worn w = WORN.get(id);
        if (w != null && w.from == skin && w.tex == tex) return w.skin;
        PlayerSkin out = dress(skin, tex);
        if (WORN.size() > 500) WORN.clear();
        WORN.put(id, new Worn(skin, tex, out));
        return out;
    }

    /** The skin with this picture as its cape and wings. */
    private static PlayerSkin dress(PlayerSkin skin, Identifier tex) {
        var t = new ClientAsset.ResourceTexture(tex, tex);
        return new PlayerSkin(skin.body(), t, t, skin.model(), skin.secure());
    }

    private static Look trying;

    /** The skin with a cape on that may still be changing: it has one picture that's painted again, so trying colours keeps nothing. */
    public static PlayerSkin tryOn(PlayerSkin skin, JsonObject c) {
        Look k = Look.of(c);
        if (!k.equals(trying)) { Gfx.texture("cape_trying", 64 * S, 32 * S, paint(k)); trying = k; }
        return dress(skin, vantage.compat.Mc.id("cape_trying"));
    }

    /** Everything the owner can pick for a cape. A cape made before 1.3.15-beta.6 has only the first two colours and a pattern. */
    private record Look(int a, int b, int third, String style, float size, boolean flip, boolean shade, String symbol, int symbolColor, String spot, int symbolSize, float edge, int edgeColor) {
        static Look of(JsonObject c) {
            int a = 0xFF000000 | Live.color(c, "a", 0x22C3E6), b = 0xFF000000 | Live.color(c, "b", 0x0F1620);
            return new Look(a, b, 0xFF000000 | Live.color(c, "c", 0xFFFFFF), Live.str(c, "style"),
                    switch (Live.str(c, "size")) { case "Small" -> 0.5f; case "Big" -> 2f; default -> 1f; },
                    Live.bool(c, "flip"), Live.bool(c, "shade"), Live.str(c, "mark"), 0xFF000000 | Live.color(c, "mc", 0xFFFFFF), Live.str(c, "spot"),
                    switch (Live.str(c, "msize")) { case "Small" -> 4; case "Big" -> 8; default -> 6; },
                    switch (Live.str(c, "edge")) { case "Thin" -> 0.5f; case "Thick" -> 1f; default -> 0f; }, 0xFF000000 | Live.color(c, "ec", 0xFFFFFF));
        }
    }

    /** The cape's picture, {@link #S} times the game's 64 x 32 cape layout. */
    public static Identifier texture(JsonObject c) {
        Look k = Look.of(c);
        String key = "cape_" + k.toString().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        return TEXTURES.computeIfAbsent(key, x -> Gfx.texture(x, 64 * S, 32 * S, paint(k)));
    }

    /** Only the back of the cape, 10 x 16 pixels times {@link #S}: for the preview while the owner is still choosing. */
    public static int[] back(JsonObject c) {
        Look k = Look.of(c);
        int[] px = new int[10 * S * 16 * S];
        for (int y = 0; y < 16 * S; y++) for (int x = 0; x < 10 * S; x++) px[y * 10 * S + x] = dot(k, x, y);
        return px;
    }

    /** Front (inside) at 12,1 and back at 1,1, each 10 x 16; the sides are the second colour or the edge's. The wings use the same colours. */
    private static int[] paint(Look k) {
        int w = 64 * S;
        int[] px = new int[w * 32 * S];
        int side = k.edge > 0 ? k.edgeColor : k.b;
        for (int y = 0; y < 17 * S; y++) for (int x = 0; x < 22 * S; x++) px[y * w + x] = side;
        for (int y = 0; y < 16 * S; y++) for (int x = 0; x < 10 * S; x++) {
            int col = dot(k, x, y);
            px[(y + S) * w + x + S] = col;
            px[(y + S) * w + x + 12 * S] = col;
        }
        for (int y = 0; y < 22 * S; y++) for (int x = 22 * S; x < 46 * S; x++) px[y * w + x] = mix(k.a, k.b, Math.min(1f, y / S / 21f));
        return px;
    }

    /** One dot of the back: the edge, over the symbol, over the pattern. */
    private static int dot(Look k, int dx, int dy) {
        float x = (dx + 0.5f) / S, y = (dy + 0.5f) / S;
        int col;
        String[] mark = SYMBOLS.get(k.symbol);
        float mx = x - (10 - k.symbolSize) / 2f, my = y - switch (k.spot) { case "Top" -> 1.5f; case "Bottom" -> 14.5f - k.symbolSize; default -> (16 - k.symbolSize) / 2f; };
        if (x < k.edge || y < k.edge || x > 10 - k.edge || y > 16 - k.edge) col = k.edgeColor;
        else if (mark != null && mx >= 0 && my >= 0 && mx < k.symbolSize && my < k.symbolSize && mark[(int) (my * 8 / k.symbolSize)].charAt((int) (mx * 8 / k.symbolSize)) == '#') col = k.symbolColor;
        else col = at(k.flip ? 10 - x : x, k.flip ? 16 - y : y, k.a, k.b, k.third, k.size, k.style);
        return k.shade ? mix(col, 0xFF000000, 0.35f * y / 16 + (((int) x) % 3 == 2 ? 0.08f : 0f)) : col;
    }

    private static final String[] MARK = {"##....##", "##....##", ".##..##.", ".##..##.", "..####..", "...##..."};   // the V of the logo

    /** The pattern's colour at x (0 to 10) and y (0 to 16). size: 1 is normal. */
    static int at(float x, float y, int a, int b, int c, float size, String style) {
        int px = (int) x, py = (int) y;
        float sx = x / size, sy = y / size;
        return switch (style) {
            case "Fade" -> mix(a, b, py / 15f);
            case "Stripes" -> odd(sy / 3) ? b : a;
            case "Diagonal" -> odd((sx + sy) / 3) ? b : a;
            case "Checks" -> odd(sx / 2) != odd(sy / 2) ? b : a;
            case "Border" -> px == 0 || py == 0 || px == 9 || py == 15 ? b : a;
            case "Half" -> x < 5 ? a : b;
            case "Logo" -> py >= 4 && py < 10 && px >= 1 && px < 9 && MARK[py - 4].charAt(px - 1) == '#' ? b : a;
            case "Columns" -> odd(sx / 2) ? b : a;
            case "Side fade" -> mix(a, b, px / 9f);
            case "Three bands" -> y < 16 / 3f ? a : y < 32 / 3f ? b : c;
            case "Three fade" -> y < 8 ? mix(a, b, y / 8) : mix(b, c, (y - 8) / 8);
            case "Zigzag" -> odd((sy + Math.abs(frac(sx / 5) - 0.5f) * 5) / 2) ? b : a;
            case "Waves" -> odd((sy + (float) Math.sin(sx * Math.PI / 2.5)) / 2.5f) ? b : a;
            case "Dots" -> { float u = frac(sx / 3.34f) - 0.5f, v = frac(sy / 3.2f) - 0.5f; yield u * u + v * v < 0.08f ? b : a; }
            case "Diamonds" -> Math.abs(frac(sx / 5) - 0.5f) + Math.abs(frac(sy / 5.34f) - 0.5f) < 0.36f ? b : a;
            case "Bricks" -> frac(sy / 2.67f) < 0.19f || frac(sx / 5 + (odd(sy / 2.67f) ? 0.5f : 0f)) < 0.1f ? b : a;
            case "Cross" -> Math.abs(x - 5) < 1 || Math.abs(y - 6) < 1 ? b : a;
            case "Rays" -> odd((float) (Math.atan2(y - 16, x - 5) / Math.PI * 9 + 20.5)) ? b : a;
            case "Camo" -> {
                double v = Math.sin(sx * 1.1 + Math.sin(sy * 0.9) * 1.6) + Math.sin(sy * 0.8 + Math.sin(sx * 0.7 + 2) * 1.8);
                yield v > 0.55 ? b : v < -0.65 ? c : a;
            }
            default -> a;
        };
    }

    private static boolean odd(float v) { return ((int) Math.floor(v) & 1) == 1; }

    private static float frac(float v) { return v - (float) Math.floor(v); }

    private static int mix(int a, int b, float t) { return vantage.ui.Theme.mix(a, b, t); }
}
