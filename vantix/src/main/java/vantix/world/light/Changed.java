package vantix.world.light;

import it.unimi.dsi.fastutil.longs.LongArrayList;

import java.util.function.Consumer;

/** The changed blocks of one chunk that one task of the light thread looks at. */
public final class Changed implements Runnable {
    public final long chunk;
    public final LongArrayList blocks = new LongArrayList();
    private final Consumer<Changed> look;

    public Changed(long chunk, Consumer<Changed> look) {
        this.chunk = chunk;
        this.look = look;
    }

    @Override public void run() { look.accept(this); }
}
