package vantix.memory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** What there is to let go of when leaving a world. */
public final class Leaving {
    private Leaving() {}

    /** Something that keeps things of the world that was left. */
    public interface World {
        void vantix$letGo();
    }

    /** A world's chunks, which are kept in a list that is made anew when the render distance changes. */
    public interface Chunks extends World {
        void vantix$store(World list);
    }

    /** What stays for as long as the game runs, but remembers things of one world. */
    private static final List<World> CACHES = new CopyOnWriteArrayList<>();

    public static void remember(World cache) {
        CACHES.add(cache);
    }

    public static void forget() {
        CACHES.forEach(World::vantix$letGo);
    }
}
