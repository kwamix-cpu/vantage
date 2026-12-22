package vantix.draw;

/**
 * An animated texture, which only moves while something shows it (2.0.0-beta.6). Whatever draws it says so by
 * {@link #vantix$seen}; one nobody looked at for a while keeps its frame until it's seen again.
 */
public interface Moving {
    /** For so many ticks after it was last seen, as frames can be slower than ticks. */
    int LASTS = 12;

    void vantix$seen();

    /** Called each tick. */
    boolean vantix$shown();

    /** What moves it. */
    interface State {
        void vantix$of(Moving of);
    }
}
