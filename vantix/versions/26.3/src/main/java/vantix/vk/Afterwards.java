package vantix.vk;

import com.mojang.renderpearl.backend.vulkan.Destroyable;
import com.mojang.renderpearl.backend.vulkan.DestructionQueue;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Memory that the graphics card is done with is given back beside the game, since a driver can take its time for that.
 * What belongs to the game's own thread is still given back there.
 */
public final class Afterwards implements DestructionQueue.Destroyer<Destroyable> {
    private static final ExecutorService BESIDE = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("Vantix graphics memory").factory());
    private static CompletableFuture<?> last = CompletableFuture.completedFuture(null);

    private final DestructionQueue.Destroyer<Destroyable> own;
    private List<Destroyable> later = new ArrayList<>();

    public Afterwards(DestructionQueue.Destroyer<Destroyable> own) { this.own = own; }

    @Override
    public void begin(int count) {
        if (last.isCompletedExceptionally()) finish();
        own.begin(count);
    }

    @Override
    public void destroy(Destroyable old) {
        if (old instanceof VulkanGpuBuffer.Direct || old instanceof VulkanGpuTexture || old instanceof VulkanGpuTextureView) later.add(old);
        else own.destroy(old);
    }

    @Override
    public void end() {
        own.end();
        if (later.isEmpty()) return;
        List<Destroyable> all = later;
        later = new ArrayList<>();
        // On one thread and in order: a texture goes after what looks at it.
        last = CompletableFuture.allOf(last, CompletableFuture.runAsync(() -> all.forEach(own::destroy), BESIDE));
    }

    /** Waits until everything is given back, and passes on what went wrong. */
    public static void finish() {
        try {
            last.join();
        } catch (CompletionException e) {
            last = CompletableFuture.completedFuture(null);
            throw e;
        }
    }
}
