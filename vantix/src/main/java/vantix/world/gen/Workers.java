package vantix.world.gen;

/** The queue that hands out the work for chunks, made to hand out several tasks at a time instead of one after the other. */
public interface Workers {
    void vantix$workers(int most);

    /** @param run is called whenever the queue has handed out everything */
    void vantix$whenIdle(Runnable run);

    static int count() { return Math.min(Runtime.getRuntime().availableProcessors() - 1, 255); }
}
