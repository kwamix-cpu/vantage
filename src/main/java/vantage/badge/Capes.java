package vantage.badge;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import vantage.compat.Gfx;
import vantage.config.Prefs;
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

    /** A cape's pictures: one, or all of a moving one. They're painted beside the game, so a player with a new cape walking up never makes it stutter. */
    private static final class Painted {
        final CapeArt.Look look;
        final int all, ms;
        final Identifier[] tex;
        final int number = made++;
        int have;
        boolean broken;
        long used;
        CompletableFuture<NativeImage[]> next;

        Painted(CapeArt.Look look, boolean moves) {
            this.look = look;
            all = moves ? look.frames() : 1;
            ms = look.anim().ms();
            tex = new Identifier[all];
        }

        /** The picture for now. Null for the moment the first one takes. */
        Identifier now() {
            used = System.currentTimeMillis();
            if (have < all) {
                if (next == null) { if (look.ready()) { int i = have; next = CompletableFuture.supplyAsync(() -> paint(look, (float) i / all, all > 1, true)); } }
                else if (next.isDone() && !broken) {
                    NativeImage[] made = painted(next);
                    if (made == null) { broken = true; return tex[0]; }   // it stays as far as it got, instead of failing on every frame
                    tex[have] = Gfx.smooth("cape_" + number + "_" + have, made);
                    have++;
                    next = null;
                }
                return tex[0];   // it stands still until every picture is there
            }
            return tex[all == 1 ? 0 : (int) (used % ms * all / ms)];
        }

        void release() {
            for (int i = 0; i < have; i++) Gfx.release(tex[i]);
            if (next != null) next.thenAccept(s -> { for (NativeImage n : s) n.close(); });
        }
    }

    private static int made;

    /** What was painted, or null when it went wrong. */
    private static NativeImage[] painted(CompletableFuture<NativeImage[]> job) {
        try {
            return job.join();
        } catch (RuntimeException e) {
            vantage.Vantage.LOG.warn("Couldn't paint a cape", e);
            return null;
        }
    }

    private static NativeImage[] paint(CapeArt.Look k, float t, boolean moves, boolean fine) {
        int s = moves ? k.dots() : fine ? k.still() : S;
        return Gfx.sizes(64 * s, 32 * s, CapeArt.paint(k, t, s));
    }

    private static final Map<UUID, Worn> WORN = new HashMap<>();
    private static final Map<CapeArt.Look, Painted> PAINTED = new HashMap<>();
    /** The pictures of each cape as it came from the server, so its design isn't read again on every frame. */
    private static final Map<JsonObject, Painted> READY = new IdentityHashMap<>();
    private static boolean moving = true;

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

    /** What the cape being made looks like: its design, which part of its round, and whether its picture is here. */
    private record Try(CapeArt.Look look, int frame, boolean ready, boolean fine) {}

    /** Where the cape being made is held in its round, 0 to 1; below 0 while it plays. */
    public static float held = -1;

    /** How far through its round the cape being made is. */
    public static float moment(JsonObject c) {
        int ms = CapeArt.Anim.of(c).ms();
        return held >= 0 ? Math.min(0.999f, held) : System.currentTimeMillis() % ms / (float) ms;
    }

    private static CapeArt.Look last;
    private static long lastAt;
    private static Try trying, next;
    private static CompletableFuture<NativeImage[]> soon;

    /**
     * The picture of a cape that may still be changing: it's one picture that's painted again, so trying things keeps nothing.
     * While you drag something, or it moves, it's painted beside the menu, a frame or two behind, so the menu stays smooth.
     */
    public static Identifier trying(JsonObject c) {
        CapeArt.Look k = CapeArt.Look.of(c);
        int all = k.moves() ? Math.max(24, k.anim().ms() / 40) : 1;
        long now = System.currentTimeMillis();
        if (!k.equals(last)) { last = k; lastAt = now; }
        Try want = new Try(k, all == 1 ? 0 : (int) (moment(c) * all), k.ready(), all == 1 && now - lastAt > 250);   // as sharp as it gets once you stop changing it
        if (soon != null && soon.isDone()) {
            NativeImage[] made = painted(soon);
            if (made != null) Gfx.smooth(name(next), made);
            trying = next;
            soon = null;
        }
        if (trying == null) { trying = new Try(k, 0, k.ready(), false); Gfx.smooth(name(trying), paint(k, 0, false, false)); }
        else if (soon == null && !want.equals(trying)) { next = want; soon = CompletableFuture.supplyAsync(() -> paint(k, (float) want.frame / all, all > 1, want.fine)); }
        return vantage.compat.Mc.id(name(trying));
    }

    /** The sharp one is bigger, and a texture that's being drawn can't change its size. */
    private static String name(Try t) { return t.fine ? "cape_trying_fine" : "cape_trying"; }

    /** Trying a cape on: there's one picture for that, so only one player at a time can. Several in one view: {@link #on}. */
    public static PlayerSkin tryOn(PlayerSkin skin, JsonObject c) { return dress(skin, trying(c)); }

    /** The skin with a cape that's finished; without it for the moment its picture takes. */
    public static PlayerSkin on(PlayerSkin skin, JsonObject c) {
        Identifier tex = texture(c);
        return tex == null ? skin : dress(skin, tex);
    }

    /** The cape's picture in the game's 64 x 32 cape layout, at this moment if it moves. Null until it's painted. The cape may not be changed afterwards. */
    public static Identifier texture(JsonObject c) {
        if (moving != Prefs.Performance.MOVING_CAPES.on()) {
            moving = !moving;
            forget(p -> true);
        }
        Painted p = READY.get(c);
        if (p == null) {
            CapeArt.Look k = CapeArt.Look.of(c);
            p = PAINTED.get(k);
            if (p == null) {
                long old = System.currentTimeMillis() - 120_000;   // nobody with it near you for a while
                forget(x -> x.used < old);
                PAINTED.put(k, p = new Painted(k, moving && k.moves()));
            }
            if (READY.size() > 500) READY.clear();
            READY.put(c, p);
        }
        return p.now();
    }

    private static void forget(java.util.function.Predicate<Painted> which) {
        PAINTED.values().removeIf(p -> {
            if (!which.test(p)) return false;
            p.release();
            READY.values().removeIf(x -> x == p);
            return true;
        });
    }
}
