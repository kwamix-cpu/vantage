package vantix.draw;

/** Counts how often the game's textures were added or taken away, so that others know when to look them up again. */
public final class TextureTimes {
    public static volatile int changes;

    private TextureTimes() {}
}
