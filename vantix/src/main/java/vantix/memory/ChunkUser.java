package vantix.memory;

import net.minecraft.util.ThreadingDetector;
import org.jspecify.annotations.Nullable;

/**
 * A piece of chunk that knows which thread is changing it. When a second thread comes in, both stop with the game's own
 * error, as they do in the game.
 */
public interface ChunkUser {
    @Nullable Thread vantix$user();

    /** Changes the thread only if it still is the first one. */
    boolean vantix$user(@Nullable Thread was, @Nullable Thread now);

    static void enter(ChunkUser chunk) {
        Thread me = Thread.currentThread();
        if (chunk.vantix$user(null, me)) return;
        Thread other = chunk.vantix$user();
        // the other one sees that it isn't alone when it's done
        chunk.vantix$user(other, me);
        throw ThreadingDetector.makeThreadingException("PalettedContainer", other);
    }

    static void leave(ChunkUser chunk) {
        if (chunk.vantix$user(Thread.currentThread(), null)) return;
        Thread other = chunk.vantix$user();
        chunk.vantix$user(other, null);
        throw ThreadingDetector.makeThreadingException("PalettedContainer", other);
    }
}
