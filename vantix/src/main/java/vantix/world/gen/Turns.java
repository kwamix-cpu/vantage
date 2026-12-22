package vantix.world.gen;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Trees, ores and structures reach into the chunks next to the one they belong to. Work that shares a chunk takes turns;
 * everything else runs at the same time. Nobody waits: work whose turn it isn't is put aside until the chunks are free.
 */
public final class Turns {
    private static final class Work<T> {
        final int x, z, reach;
        final Supplier<CompletableFuture<T>> what;
        final CompletableFuture<T> done = new CompletableFuture<>();

        Work(int x, int z, int reach, Supplier<CompletableFuture<T>> what) {
            this.x = x;
            this.z = z;
            this.reach = reach;
            this.what = what;
        }

        void run(Turns turns) {
            CompletableFuture<T> r;
            try {
                r = what.get();
            } catch (Throwable t) {
                r = CompletableFuture.failedFuture(t);
            }
            // what goes on after this doesn't touch the blocks
            turns.free(this);
            r.whenComplete((v, e) -> { if (e != null) done.completeExceptionally(e); else done.complete(v); });
        }
    }

    final Object animals = new Object();
    /** Each chunk in use, with the work that waits for it. */
    private final Long2ObjectOpenHashMap<List<Work<?>>> busy = new Long2ObjectOpenHashMap<>();

    public <T> CompletableFuture<T> take(int x, int z, int reach, Supplier<CompletableFuture<T>> what) {
        Work<T> w = new Work<>(x, z, reach, what);
        if (start(w)) w.run(this);
        return w.done;
    }

    private static long key(int x, int z) { return (long) z << 32 | x & 0xFFFFFFFFL; }

    private synchronized boolean start(Work<?> w) {
        for (int z = w.z - w.reach; z <= w.z + w.reach; z++) {
            for (int x = w.x - w.reach; x <= w.x + w.reach; x++) {
                long k = key(x, z);
                List<Work<?>> waiting = busy.get(k);
                if (waiting == null) continue;
                if (waiting == NONE) busy.put(k, waiting = new ArrayList<>(4));
                waiting.add(w);
                return false;
            }
        }
        for (int z = w.z - w.reach; z <= w.z + w.reach; z++) for (int x = w.x - w.reach; x <= w.x + w.reach; x++) busy.put(key(x, z), NONE);
        return true;
    }

    private void free(Work<?> w) {
        List<Work<?>> next = null;
        synchronized (this) {
            List<Work<?>> waited = null;
            for (int z = w.z - w.reach; z <= w.z + w.reach; z++) {
                for (int x = w.x - w.reach; x <= w.x + w.reach; x++) {
                    List<Work<?>> waiting = busy.remove(key(x, z));
                    if (waiting.isEmpty()) continue;
                    if (waited == null) waited = waiting; else waited.addAll(waiting);
                }
            }
            if (waited != null) for (Work<?> o : waited) if (start(o)) (next == null ? next = new ArrayList<>(4) : next).add(o);
        }
        if (next != null) for (Work<?> o : next) Util.backgroundExecutor().execute(() -> o.run(this));
    }

    private static final List<Work<?>> NONE = List.of();
}
