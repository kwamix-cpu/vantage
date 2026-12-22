package vantix.world.light;

import net.minecraft.util.Util;
import net.minecraft.world.level.lighting.LightEngine;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/** Light from blocks and light from the sky never touch each other, so a big change can be worked out by two cores. */
public final class Together {
    /** Below this many blocks, waking another core up costs more than it saves. */
    private static final int WORTH_IT = 24;

    /** How much one kind of light has to do. */
    public interface Side { int vantix$waiting(); }

    private Together() {}

    public static int run(LightEngine<?, ?> block, LightEngine<?, ?> sky) {
        if (((Side) block).vantix$waiting() < WORTH_IT || ((Side) sky).vantix$waiting() < WORTH_IT) return block.runLightUpdates() + sky.runLightUpdates();
        AtomicBoolean taken = new AtomicBoolean();
        CompletableFuture<Integer> other = new CompletableFuture<>();
        Util.backgroundExecutor().execute(() -> {
            if (!taken.compareAndSet(false, true)) return;
            try {
                other.complete(sky.runLightUpdates());
            } catch (Throwable t) {
                other.completeExceptionally(t);
            }
        });
        int count;
        try {
            count = block.runLightUpdates();
        } finally {
            // when no other core had time for it, it's done here, so this never waits for work that hasn't begun
            if (taken.compareAndSet(false, true)) other.complete(sky.runLightUpdates());
            else other.exceptionally(t -> 0).join();
        }
        return count + other.join();
    }
}
