package vantix.speed;

/** Counts how often a chest, hopper or other block with contents said that it changed. */
public interface Stamped {
    int vantix$stamp();

    void vantix$touch();
}
