package vantix.speed;

import java.util.List;

/** How many entities of a few kinds are in a 16x16x16 part of the world. */
public interface SolidCount {
    /** Those that can be bumped into, dropped items, and those that hold items. */
    int SOLID = 0, ITEMS = 1, HOLDERS = 2, KINDS = 3;

    int vantix$count(int kind);

    void vantix$join(Crowd world, long place);

    List<?> vantix$all();
}
