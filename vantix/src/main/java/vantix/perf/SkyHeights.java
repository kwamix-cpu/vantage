package vantix.perf;

/** On chunks, with ScalableLux: how far down the sky's light comes, as Vantix worked it out. */
public interface SkyHeights {
    /** A block is another one now, so it's worked out again the next time somebody asks. */
    void vantix$changed();
}
