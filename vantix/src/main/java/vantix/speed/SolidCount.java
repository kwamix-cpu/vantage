package vantix.speed;

/** How many entities in a 16x16x16 part of the world can be bumped into. */
public interface SolidCount {
    int vantix$solids();

    void vantix$countIn(int[] all);

    java.util.List<?> vantix$all();
}
