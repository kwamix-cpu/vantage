package vantix.memory;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import java.util.function.BiFunction;

/**
 * Every name in the game's registries: one table that holds nothing but the names themselves. The game wraps each one in
 * three more objects to find it again. Looking a name up doesn't make anything and doesn't wait for other threads.
 */
public final class Keys {
    private Keys() {}

    /** Twice as many places as names or more, so there's always an empty one to stop at. Its length is a power of two. */
    private static volatile ResourceKey<?>[] table = new ResourceKey<?>[1 << 15];
    private static int count;

    private static int place(Identifier registry, Identifier name) {
        int hash = (registry.hashCode() * 31 + name.hashCode()) * 0x9E3779B9;
        return hash ^ hash >>> 16;
    }

    private static ResourceKey<?> find(ResourceKey<?>[] table, Identifier registry, Identifier name) {
        for (int i = place(registry, name) & table.length - 1; ; i = i + 1 & table.length - 1) {
            ResourceKey<?> key = table[i];
            if (key == null || key.identifier().equals(name) && key.registry().equals(registry)) return key;
        }
    }

    public static ResourceKey<?> of(Identifier registry, Identifier name, BiFunction<Identifier, Identifier, ResourceKey<?>> make) {
        // the names never change once made and are only ever added, so whatever is found without the lock is right
        ResourceKey<?> key = find(table, registry, name);
        if (key != null) return key;
        synchronized (Keys.class) {
            ResourceKey<?>[] now = table;
            key = find(now, registry, name);
            if (key != null) return key;
            key = make.apply(registry, name);
            if (++count * 2 > now.length) {
                ResourceKey<?>[] bigger = new ResourceKey<?>[now.length * 2];
                for (ResourceKey<?> old : now) if (old != null) put(bigger, old);
                table = now = bigger;
            }
            put(now, key);
            return key;
        }
    }

    private static void put(ResourceKey<?>[] table, ResourceKey<?> key) {
        int i = place(key.registry(), key.identifier()) & table.length - 1;
        while (table[i] != null) i = i + 1 & table.length - 1;
        table[i] = key;
    }
}
