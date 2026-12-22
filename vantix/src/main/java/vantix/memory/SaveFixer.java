package vantix.memory;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.DataFixerBuilder;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.serialization.Dynamic;
import org.jspecify.annotations.Nullable;
import vantix.Vantix;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * The converter for worlds and settings from older versions of the game. It knows every version since 1.8, which takes a
 * while to set up and a lot of memory, and most of the time nothing needs converting. So it's set up when something does,
 * and forgotten when nothing has needed it for a while.
 */
public final class SaveFixer implements DataFixer {
    private static final long IDLE = TimeUnit.MINUTES.toNanos(3);
    /** Where the converter's library remembers how types are rewritten, for as long as the game runs. */
    private static final String[] REMEMBERED = {
            "com.mojang.datafixers.types.Type", "com.mojang.datafixers.DSL$Instances", "com.mojang.datafixers.functions.Fold"};

    private final Supplier<DataFixer> setUp;
    private @Nullable DataFixer fixer;
    private int using;
    private long used;

    public SaveFixer(Supplier<DataFixer> setUp) {
        this.setUp = setUp;
    }

    /** What the game keeps its converter in. It also warms it up when the game starts, which there's no need for here. */
    public static DataFixerBuilder.Result result(Supplier<DataFixer> setUp) {
        SaveFixer fixer = new SaveFixer(setUp);
        return new DataFixerBuilder(0).new Result(null) {
            @Override
            public DataFixer fixer() {
                return fixer;
            }

            @Override
            public CompletableFuture<?> optimize(Set<DSL.TypeReference> types, Executor executor) {
                return CompletableFuture.completedFuture(null);
            }
        };
    }

    @Override
    public <T> Dynamic<T> update(DSL.TypeReference type, Dynamic<T> input, int version, int newVersion) {
        if (version >= newVersion) return input;
        DataFixer fixer = take();
        try {
            return fixer.update(type, input, version, newVersion);
        } finally {
            done();
        }
    }

    @Override
    public Schema getSchema(int key) {
        DataFixer fixer = take();
        try {
            return fixer.getSchema(key);
        } finally {
            done();
        }
    }

    private synchronized DataFixer take() {
        if (fixer == null) {
            long start = System.nanoTime();
            fixer = setUp.get();
            Vantix.LOG.info("Set up the converter for older saves in {} ms", (System.nanoTime() - start) / 1_000_000);
            Thread idle = new Thread(this::forgetWhenIdle, "Vantix save converter");
            idle.setDaemon(true);
            idle.start();
        }
        using++;
        return fixer;
    }

    private synchronized void done() {
        using--;
        used = System.nanoTime();
    }

    private void forgetWhenIdle() {
        try {
            do Thread.sleep(TimeUnit.SECONDS.toMillis(20)); while (!forget());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private synchronized boolean forget() {
        if (using > 0 || System.nanoTime() - used < IDLE) return false;
        fixer = null;
        for (String holder : REMEMBERED) clear(holder);
        return true;
    }

    /** Empties the maps the library only ever adds to. It fills them again when it needs them. */
    private static void clear(String holder) {
        try {
            for (Field field : Class.forName(holder).getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) || field.getType() != Map.class || !field.getName().endsWith("_CACHE")) continue;
                field.setAccessible(true);
                ((Map<?, ?>) field.get(null)).clear();
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            Vantix.LOG.debug("Couldn't empty {}", holder, e);
        }
    }
}
