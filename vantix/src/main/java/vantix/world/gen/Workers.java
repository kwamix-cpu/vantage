package vantix.world.gen;

/** The queue that hands out the work for new chunks, made to hand out several at a time instead of one after the other. */
public interface Workers {
    void vantix$workers(int most);

    static int count() { return Math.min(Runtime.getRuntime().availableProcessors() - 1, 255); }
}
