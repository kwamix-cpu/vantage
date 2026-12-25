package vantage.badge;

import com.google.gson.JsonObject;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import vantage.compat.Gfx;
import vantage.remote.Live;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Vantage capes: what the owner designed, worn over the game's own on Vantage players. {@link CapeArt} paints them. */
public final class Capes {
    private Capes() {}

    public static final int S = CapeArt.S;

    private record Worn(PlayerSkin from, Identifier tex, PlayerSkin skin) {}

    private static final Map<UUID, Worn> WORN = new HashMap<>();
    private static final Map<CapeArt.Look, Identifier> TEXTURES = new HashMap<>();
    private static final Map<CapeArt.Look, CompletableFuture<int[]>> PAINTING = new HashMap<>();
    /** The picture of each cape as it came from the server, so its design isn't read again on every frame. */
    private static final Map<JsonObject, Identifier> READY = new IdentityHashMap<>();

    /** The player's skin with their Vantage cape on it, or the skin as it was. Render thread. */
    public static PlayerSkin wear(UUID id, PlayerSkin skin) {
        JsonObject c = skin == null ? null : Live.cape(id);
        if (c == null) return skin;
        Identifier tex = texture(c);
        if (tex == null) return skin;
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

    private static CapeArt.Look trying, next;
    private static CompletableFuture<int[]> soon;

    /**
     * The picture of a cape that may still be changing: it's one picture that's painted again, so trying things keeps nothing.
     * While you drag something it's painted beside the menu, a frame or two behind, so the menu stays smooth.
     */
    public static Identifier trying(JsonObject c) {
        CapeArt.Look k = CapeArt.Look.of(c);
        if (soon != null && soon.isDone()) {
            Gfx.texture("cape_trying", 64 * S, 32 * S, soon.join());
            trying = next;
            soon = null;
        }
        if (trying == null) { Gfx.texture("cape_trying", 64 * S, 32 * S, CapeArt.paint(k)); trying = k; }
        else if (soon == null && !k.equals(trying)) { next = k; soon = CompletableFuture.supplyAsync(() -> CapeArt.paint(k)); }
        return vantage.compat.Mc.id("cape_trying");
    }

    public static PlayerSkin tryOn(PlayerSkin skin, JsonObject c) { return dress(skin, trying(c)); }

    /**
     * The cape's picture, {@link #S} times the game's 64 x 32 cape layout. Null for the moment it takes to paint: that happens
     * beside the game, so a player with a new cape walking up never makes it stutter. The cape may not be changed afterwards.
     */
    public static Identifier texture(JsonObject c) {
        Identifier id = READY.get(c);
        if (id != null) return id;
        CapeArt.Look k = CapeArt.Look.of(c);
        id = TEXTURES.get(k);
        if (id == null) {
            CompletableFuture<int[]> f = PAINTING.computeIfAbsent(k, x -> CompletableFuture.supplyAsync(() -> CapeArt.paint(x)));
            if (!f.isDone()) return null;
            PAINTING.remove(k);
            id = Gfx.texture("cape_" + TEXTURES.size(), 64 * S, 32 * S, f.join());
            TEXTURES.put(k, id);
        }
        if (READY.size() > 500) READY.clear();
        READY.put(c, id);
        return id;
    }
}
