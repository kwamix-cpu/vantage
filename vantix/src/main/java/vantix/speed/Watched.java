package vantix.speed;

/** A world that wakes sleeping hoppers when a block next to them changes. */
public interface Watched {
    Idle.Watch vantix$blocks();
}
