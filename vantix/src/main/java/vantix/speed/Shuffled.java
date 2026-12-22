package vantix.speed;

/** The game's shuffled list, without a stream around it. */
public interface Shuffled<U> {
    int vantix$size();

    U vantix$at(int i);
}
