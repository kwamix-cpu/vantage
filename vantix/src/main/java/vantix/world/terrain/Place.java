package vantix.world.terrain;

/** Where in a chunk the terrain is being worked out, for everything that is blended between the corners of a cell. */
public final class Place {
    public boolean started, filling;
    /** How far into the cell, from 0 to 1. */
    public double x, y, z;
    /** Goes up with every new line of blocks along z, and with every new cell. */
    public long line, cell;
    public int width, height;

    /** One for each chunk. */
    public interface Holder {
        Place vantix$place();
        int vantix$inX();
        int vantix$inY();
        int vantix$inZ();
    }
}
