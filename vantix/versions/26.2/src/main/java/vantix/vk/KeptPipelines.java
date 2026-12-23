package vantix.vk;

import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPipelineCacheCreateInfo;
import vantix.Vantix;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.LongFunction;
import java.util.function.Supplier;
import java.util.zip.CRC32;

/**
 * The driver turns every shader into the graphics card's own language, and can keep what it made. The game doesn't ask
 * it to, so every start does all of it again. Here it's kept in a file, written a while after new ones were made so a
 * crash later on doesn't lose them.
 */
public final class KeptPipelines {
    public interface Holder { KeptPipelines vantix$pipelines(); }

    private static final int SUM = 4, HEADER = 32;

    /** Taken together by all that use the driver's store, and alone to throw it away. */
    private final ReadWriteLock use = new ReentrantReadWriteLock();
    private final AtomicBoolean waiting = new AtomicBoolean();
    private @Nullable VkDevice device;
    private long store;
    private boolean closed;

    private static Path file() { return FabricLoader.getInstance().getGameDir().resolve("vantix").resolve("pipelines.bin"); }

    public void open(VkDevice device) {
        this.device = device;
        byte[] kept = read();
        ByteBuffer from = kept == null ? null : MemoryUtil.memAlloc(kept.length).put(0, kept);
        try {
            store = create(from);
            if (store == 0 && from != null) store = create(null);
        } finally {
            MemoryUtil.memFree(from);
        }
    }

    /** The driver checks that what's kept is from the same card and driver, and starts empty if not. */
    private long create(@Nullable ByteBuffer from) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer made = stack.callocLong(1);
            var info = VkPipelineCacheCreateInfo.calloc(stack).sType$Default().pInitialData(from);
            return VK10.vkCreatePipelineCache(device, info, null, made) == VK10.VK_SUCCESS ? made.get(0) : 0;
        }
    }

    /** Makes something that needs the device, which can't be closed meanwhile. Shaders are made on several threads. */
    public <T> T whileOpen(Supplier<T> make) {
        use.readLock().lock();
        try {
            if (closed) throw new IllegalStateException("The game is closing");
            return make.get();
        } finally {
            use.readLock().unlock();
        }
    }

    public int make(LongFunction<Integer> make) {
        use.readLock().lock();
        try {
            int result = make.apply(store);
            if (store != 0 && waiting.compareAndSet(false, true)) CompletableFuture.delayedExecutor(30, TimeUnit.SECONDS).execute(this::keep);
            return result;
        } finally {
            use.readLock().unlock();
        }
    }

    /** Nothing new from here on. */
    public void stop() {
        use.writeLock().lock();
        closed = true;
        use.writeLock().unlock();
    }

    public void close() {
        keep();
        use.writeLock().lock();
        try {
            closed = true;
            if (store != 0) VK10.vkDestroyPipelineCache(device, store, null);
            store = 0;
        } finally {
            use.writeLock().unlock();
        }
    }

    private synchronized void keep() {
        if (!waiting.getAndSet(false)) return;
        byte[] all = null;
        use.readLock().lock();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer size = stack.callocPointer(1);
            if (store == 0 || VK10.vkGetPipelineCacheData(device, store, size, null) != VK10.VK_SUCCESS || size.get(0) <= HEADER || size.get(0) > Integer.MAX_VALUE - 64) return;
            ByteBuffer data = MemoryUtil.memAlloc((int) size.get(0));
            try {
                // Less than everything if others added to it since.
                int result = VK10.vkGetPipelineCacheData(device, store, size, data);
                if (result != VK10.VK_SUCCESS && result != VK10.VK_INCOMPLETE || size.get(0) <= HEADER) return;
                all = new byte[(int) size.get(0)];
                data.get(0, all);
            } finally {
                MemoryUtil.memFree(data);
            }
        } finally {
            use.readLock().unlock();
        }
        write(all);
    }

    private static int sum(byte[] all, int from) {
        CRC32 sum = new CRC32();
        sum.update(all, from, all.length - from);
        return (int) sum.getValue();
    }

    private static byte @Nullable [] read() {
        try {
            byte[] all = Files.readAllBytes(file());
            // Some drivers crash on a file that was cut off.
            if (all.length <= SUM + HEADER || ByteBuffer.wrap(all).getInt() != sum(all, SUM)) return null;
            return java.util.Arrays.copyOfRange(all, SUM, all.length);
        } catch (NoSuchFileException e) {
            return null;
        } catch (IOException e) {
            Vantix.LOG.warn("Can't read the kept shaders", e);
            return null;
        }
    }

    private static void write(byte[] all) {
        Path to = file();
        try {
            Files.createDirectories(to.getParent());
            Path part = Files.createTempFile(to.getParent(), "pipelines", ".tmp");
            try {
                Files.write(part, ByteBuffer.allocate(SUM + all.length).putInt(sum(all, 0)).put(all).array());
                Files.move(part, to, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(part);
            }
        } catch (IOException e) {
            Vantix.LOG.warn("Can't keep the shaders", e);
        }
    }
}
