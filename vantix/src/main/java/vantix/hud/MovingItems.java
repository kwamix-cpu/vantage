package vantix.hud;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.jspecify.annotations.Nullable;
import vantix.compat.ItemParts;
import vantix.config.Prefs;

/**
 * Items in menus that move, such as enchanted ones, a clock or a compass. The game draws each of them anew in every
 * frame. Here an item with a moving texture is drawn again when its texture took a step, and the shine of a flat item
 * is laid over its picture, so the picture itself stays. Anything else that moves is drawn as often as the HUD is.
 */
public final class MovingItems {
    private MovingItems() {}

    /** Why an item moves. */
    public static final int TEXTURE = 1, SHINE = 2, OTHER = 4;

    /** Counts the steps of moving textures. */
    public static long steps;

    /** One picture of a moving item. */
    private static final class Spot {
        int why;
        long step, drawn;
        /** Where the item's texture is: left, top, right, bottom. Only when its shine can be laid over it. */
        float @Nullable [] shine;
    }

    private static final Long2ObjectOpenHashMap<Spot> SPOTS = new Long2ObjectOpenHashMap<>();
    private static long now, wait;

    /** At the start of a frame's items. */
    public static void frame() {
        now = System.nanoTime();
        // a little early, so that a screen with the same rate never misses its turn
        wait = Prefs.Performance.KEEP_HUD.on() ? 750_000_000L / Prefs.Performance.HUD_RATE.i() : 0;
    }

    /** All pictures are gone. */
    public static void forget() { SPOTS.clear(); }

    private static long key(int x, int y) { return (long) x << 32 | y; }

    /** Whether the item's picture has to be drawn again. Only for items that move. */
    public static boolean again(int x, int y) {
        Spot s = SPOTS.get(key(x, y));
        if (s == null) return true;
        if ((s.why & TEXTURE) != 0 && s.step != steps) return true;
        return (s.why & (SHINE | OTHER)) != 0 && s.shine == null && s.drawn != now && now - s.drawn >= wait;
    }

    /** The item is about to be drawn here. True when it has to be drawn without its shine. */
    public static boolean draws(ItemStackRenderState item, int x, int y) {
        if (!item.isAnimated()) {
            SPOTS.remove(key(x, y));
            return false;
        }
        Spot s = SPOTS.computeIfAbsent(key(x, y), k -> new Spot());
        s.why = ItemParts.why(item);
        s.shine = (s.why & SHINE) != 0 ? ItemParts.shine(item) : null;
        s.step = steps;
        s.drawn = now;
        return s.shine != null;
    }

    /** Where the texture of the shine starts and ends, or null when the picture has its shine or needs none. */
    public static float @Nullable [] shine(ItemStackRenderState item, int x, int y) {
        if (!item.isAnimated()) return null;
        Spot s = SPOTS.get(key(x, y));
        return s == null ? null : s.shine;
    }
}
