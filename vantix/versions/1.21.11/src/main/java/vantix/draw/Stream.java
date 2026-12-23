package vantix.draw;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;

/**
 * What is drawn once and then thrown away, entities for example. The game puts each piece over the one before it, and
 * the graphics card has to finish with that first or keep a copy. Here a picture's pieces go one after the other.
 */
public final class Stream {
    private Stream() {}

    private static final int USAGE = GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_INDEX;
    /** Draws everything itself, and knows only the game's way. */
    private static final boolean OTHER = FabricLoader.getInstance().isModLoaded("vulkanmod");
    private static final int LEAST = 4 << 20, MOST = 32 << 20;
    /** How many pictures in a row have to need little before the room is made smaller. */
    private static final int CALM = 600;

    private static @Nullable MappableRingBuffer rooms;
    private static @Nullable GpuBuffer room;
    private static int size = LEAST, end, calm;
    private static long asked, most;

    /** Where {@code data} went, in steps of {@code step} bytes, or -1 when there's no room and the game has to do it its own way. */
    public static int put(ByteBuffer data, int step) {
        int length = data.remaining(), at = (end + step - 1) / step * step;
        asked += length + step;
        if (OTHER || length == 0 || (long) at + length > size) return -1;
        if (rooms == null) rooms = new MappableRingBuffer(() -> "Vantix stream", USAGE, size);
        if (room == null) room = rooms.currentBuffer();
        try (GpuBuffer.MappedView view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(room.slice(at, length), false, true)) {
            view.data().put(0, data, data.position(), length);
        }
        end = at + length;
        return at / step;
    }

    public static @Nullable GpuBuffer room() { return room; }

    /** After every picture: on to the next room, and to a size that fits. */
    public static void next() {
        room = null;
        if (end > 0) rooms.rotate();
        end = 0;
        most = Math.max(most, asked);
        asked = 0;
        if (most > size && size < MOST || ++calm >= CALM) {
            int fits = (int) Math.clamp(Long.highestOneBit(Math.max(most, 2) - 1) << 1, LEAST, MOST);
            if (fits > size || fits <= size / 4) {
                close();
                size = fits;
            }
            most = 0;
            calm = 0;
        }
    }

    public static void close() {
        if (rooms != null) rooms.close();
        rooms = null;
        room = null;
        end = 0;
    }
}
