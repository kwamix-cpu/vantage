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

/** Vantage capes: drawn from two colours and a pattern the owner picked, worn over the game's own on Vantage players. */
public final class Capes {
    private Capes() {}

    public static final String[] STYLES = {"Plain", "Fade", "Stripes", "Diagonal", "Checks", "Border", "Half", "Logo"};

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
        var t = new ClientAsset.ResourceTexture(tex, tex);
        PlayerSkin out = new PlayerSkin(skin.body(), t, t, skin.model(), skin.secure());
        if (WORN.size() > 500) WORN.clear();
        WORN.put(id, new Worn(skin, tex, out));
        return out;
    }

    /** The cape's picture in the game's 64 x 32 cape layout. */
    public static Identifier texture(JsonObject c) {
        int a = 0xFF000000 | Live.color(c, "a", 0x22C3E6), b = 0xFF000000 | Live.color(c, "b", 0x0F1620);
        String style = Live.str(c, "style"), key = "cape_" + Integer.toHexString(a) + "_" + Integer.toHexString(b) + "_" + style.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]", "");
        return TEXTURES.computeIfAbsent(key, k -> Gfx.texture(k, 64, 32, paint(a, b, style)));
    }

    /** Front (inside) at 12,1 and back at 1,1, each 10 x 16; the edges are the second colour. The wings use the same colours. */
    static int[] paint(int a, int b, String style) {
        int[] px = new int[64 * 32];
        for (int y = 0; y < 17; y++) for (int x = 0; x < 22; x++) px[y * 64 + x] = b;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 10; x++) {
            int col = at(x, y, a, b, style);
            px[(y + 1) * 64 + x + 1] = col;
            px[(y + 1) * 64 + x + 12] = col;
        }
        for (int y = 0; y < 22; y++) for (int x = 22; x < 46; x++) px[y * 64 + x] = mix(a, b, Math.min(1f, y / 21f));
        return px;
    }

    private static final String[] MARK = {"##....##", "##....##", ".##..##.", ".##..##.", "..####..", "...##..."};   // the V of the logo

    static int at(int x, int y, int a, int b, String style) {
        return switch (style) {
            case "Fade" -> mix(a, b, y / 15f);
            case "Stripes" -> y / 3 % 2 == 0 ? a : b;
            case "Diagonal" -> (x + y) / 3 % 2 == 0 ? a : b;
            case "Checks" -> (x / 2 + y / 2) % 2 == 0 ? a : b;
            case "Border" -> x == 0 || y == 0 || x == 9 || y == 15 ? b : a;
            case "Half" -> x < 5 ? a : b;
            case "Logo" -> y >= 4 && y < 10 && x >= 1 && x < 9 && MARK[y - 4].charAt(x - 1) == '#' ? b : a;
            default -> a;
        };
    }

    private static int mix(int a, int b, float t) { return vantage.ui.Theme.mix(a, b, t); }
}
