package vantix.perf;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

/**
 * Remembers what a function gave for two things. The game's own makes a pair of the two for every question, and mobs ask for
 * their render type this way in each frame. Here the first thing finds a small map for the second, so nothing is made.
 */
public final class TwoKeys<A, B, R> implements BiFunction<A, B, R> {
    private final BiFunction<A, B, R> make;
    private final Map<A, Map<B, R>> known = new ConcurrentHashMap<>();

    public TwoKeys(BiFunction<A, B, R> make) { this.make = make; }

    @Override public R apply(A a, B b) {
        Map<B, R> of = known.get(a);
        if (of == null) of = known.computeIfAbsent(a, k -> new ConcurrentHashMap<>(4));
        R r = of.get(b);
        return r != null ? r : of.computeIfAbsent(b, k -> make.apply(a, k));
    }

    @Override public String toString() { return "memoize/2[function=" + make + ", size=" + known.values().stream().mapToInt(Map::size).sum() + "]"; }
}
