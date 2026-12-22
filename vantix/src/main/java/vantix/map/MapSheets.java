package vantix.map;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.lwjgl.system.MemoryUtil;
import vantix.compat.MapSheet;
import vantix.compat.Mc;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Every map you see, side by side on a few big textures, so that a wall of maps is one draw and not one for each map.
 * When a map changes, only the rows that did are sent to the graphics card again.
 */
public final class MapSheets {
    private MapSheets() {}

    /** What a map's drawing knows about where on a sheet the map is. */
    public interface Spot {
        void vantix$place(Place place);
        Place vantix$place();
    }

    /** One map on its sheet. The edges are a hair inside, so that the map next to it never shows. */
    public static final class Place {
        public final Identifier sheet;
        public final float u0, v0, u1, v1;
        private final MapSheet texture;
        private final int x, y;
        private final byte[] sent = new byte[SIDE * SIDE];
        private MapItemSavedData data;
        private boolean fresh = true, changed = true;

        private Place(Identifier sheet, MapSheet texture, int x, int y) {
            this.sheet = sheet;
            this.texture = texture;
            this.x = x;
            this.y = y;
            float side = texture.side;
            u0 = (x + 0.01F) / side;
            v0 = (y + 0.01F) / side;
            u1 = (x + SIDE - 0.01F) / side;
            v1 = (y + SIDE - 0.01F) / side;
        }
    }

    private static final int SIDE = 128;
    private static final Int2ObjectOpenHashMap<Place> PLACES = new Int2ObjectOpenHashMap<>();
    private static final List<Identifier> SHEETS = new ArrayList<>();
    private static final int[] COLORS = new int[256];
    private static MapSheet last;
    private static int used;
    private static ByteBuffer pixels;

    public static Place place(TextureManager textures, MapId id, MapItemSavedData data) {
        Place p = PLACES.get(id.id());
        if (p == null) PLACES.put(id.id(), p = add(textures));
        if (p.data != data) {
            p.data = data;
            p.changed = true;
        }
        if (p.changed) send(p);
        return p;
    }

    /** The server sent more of this map. */
    public static void changed(MapId id) {
        Place p = PLACES.get(id.id());
        if (p != null) p.changed = true;
    }

    public static void clear(TextureManager textures) {
        PLACES.clear();
        SHEETS.forEach(textures::release);
        SHEETS.clear();
        last = null;
    }

    private static Place add(TextureManager textures) {
        if (last == null || used == (last.side / SIDE) * (last.side / SIDE)) {
            if (SHEETS.isEmpty()) for (int i = 0; i < 256; i++) COLORS[i] = pixel(MapColor.getColorFromPackedId(i));
            Identifier name = Mc.id("maps/" + SHEETS.size());
            // most worlds have a few maps, map art has hundreds
            last = new MapSheet(name.toString(), SHEETS.isEmpty() ? 1024 : 2048);
            textures.register(name, last);
            SHEETS.add(name);
            used = 0;
        }
        int across = last.side / SIDE, at = used++;
        return new Place(SHEETS.getLast(), last, at % across * SIDE, at / across * SIDE);
    }

    private static int pixel(int argb) { return argb & 0xFF00FF00 | (argb & 0xFF) << 16 | argb >> 16 & 0xFF; }

    private static void send(Place p) {
        p.changed = false;
        byte[] now = p.data.colors, sent = p.sent;
        int from = 0, to = sent.length - 1;
        if (!p.fresh) {
            while (from <= to && now[from] == sent[from]) from++;
            if (from > to) return;
            while (now[to] == sent[to]) to--;
        }
        p.fresh = false;
        int row = from / SIDE, rows = to / SIDE - row + 1;
        if (pixels == null) pixels = MemoryUtil.memAlloc(SIDE * SIDE * 4);
        System.arraycopy(now, row * SIDE, sent, row * SIDE, rows * SIDE);
        long at = MemoryUtil.memAddress0(pixels);
        for (int i = row * SIDE, end = i + rows * SIDE; i < end; i++, at += 4) MemoryUtil.memPutInt(at, COLORS[now[i] & 0xFF]);
        pixels.position(0).limit(rows * SIDE * 4);
        p.texture.write(pixels, p.x, p.y + row, SIDE, rows);
        pixels.clear();
    }
}
