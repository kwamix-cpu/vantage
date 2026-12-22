package vantix.world.light;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * The blocks light still has to spread from, kept for each area of 2x2 chunks. Working through one area at a time keeps
 * the processor in the same few sections. Light goes 15 blocks at most, so two areas with another one between them never
 * reach the same section, and can be worked on at once.
 */
public final class Waiting {
    /** The areas in four groups; areas of one group never touch each other. Each is a list of places and entries in turns. */
    private List<List<LongArrayList>> groups = fresh();
    private final Long2ObjectOpenHashMap<LongArrayList> byPlace = new Long2ObjectOpenHashMap<>();
    private long lastPlace;
    private LongArrayList last;
    private int count, bright;

    private static List<List<LongArrayList>> fresh() { return List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()); }

    public boolean isEmpty() { return count == 0; }

    public int size() { return count; }

    /** How many of them are bright enough to reach a thousand blocks and more. */
    int bright() { return bright; }

    /** @param entry the brightness in the lowest four bits, then the ways and marks as the game has them */
    public void add(long node, long entry) {
        int x = BlockPos.getX(node) >> 5, z = BlockPos.getZ(node) >> 5;
        long place = (long) x << 32 | z & 0xFFFFFFFFL;
        LongArrayList l = last;
        if (l == null || place != lastPlace) {
            l = byPlace.get(place);
            if (l == null) {
                byPlace.put(place, l = new LongArrayList());
                groups.get((x & 1) << 1 | z & 1).add(l);
            }
            last = l;
            lastPlace = place;
        }
        l.add(node);
        l.add(entry);
        count++;
        if ((entry & 15) > 8) bright++;
    }

    List<List<LongArrayList>> take() {
        List<List<LongArrayList>> all = groups;
        groups = fresh();
        byPlace.clear();
        byPlace.trim(64);
        last = null;
        count = 0;
        bright = 0;
        return all;
    }
}
