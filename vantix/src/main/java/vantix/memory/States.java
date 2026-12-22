package vantix.memory;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * All states of one block or fluid. The game gives every state its own list of values and its own lists of the states next
 * to it. Here a state only keeps a number: the places of its values, packed together. One table per block turns that number
 * into values, and a changed number into the other state.
 */
public final class States {
    /** A state that can be found in a table. */
    public interface Member {
        void vantix$join(States states, int number);
    }

    /** Values are asked for by the place of the property, in the order the state itself has them. */
    private final Object[] states;
    /** For a block where most numbers aren't a state. */
    private final Int2ObjectOpenHashMap<Object> few;
    /** For each property: how far its place is moved in the number, how many bits it has, and where its values start. */
    private final int[] where;
    private final Object[] values;
    public final Property<?>[] properties;

    private States(Property<?>[] properties, int all) {
        int count = properties.length, bits = 0;
        this.properties = properties;
        where = new int[count];
        List<Object> every = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            List<?> possible = properties[i].getPossibleValues();
            int wide = 32 - Integer.numberOfLeadingZeros(possible.size() - 1);
            where[i] = bits | wide << 8 | every.size() << 16;
            every.addAll(possible);
            bits += wide;
        }
        values = Shared.values(every);
        boolean full = bits < 30 && 1 << bits <= Math.max(64, all * 8);
        states = full ? new Object[1 << bits] : null;
        few = full ? null : new Int2ObjectOpenHashMap<>(all);
    }

    /** Puts the states of a block in one table. {@code valueOf} reads a value the way the game kept it. */
    public static <S> void gather(Collection<Property<?>> of, List<S> all, Reader<S> valueOf) {
        if (of.isEmpty()) return;
        States table = new States(of.toArray(Property[]::new), all.size());
        int[] numbers = new int[all.size()];
        for (int s = 0; s < numbers.length; s++) {
            int number = 0;
            for (int i = 0; i < table.properties.length; i++) number |= place(table.properties[i], valueOf.read(all.get(s), table.properties[i], i)) << table.where[i];
            numbers[s] = number;
            if (table.few == null) table.states[number] = all.get(s);
            else table.few.put(number, all.get(s));
        }
        for (int s = 0; s < numbers.length; s++) ((Member) all.get(s)).vantix$join(table, numbers[s]);
    }

    public interface Reader<S> {
        Comparable<?> read(S state, Property<?> property, int index);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> int place(Property<T> property, Comparable<?> value) { return property.getInternalIndex((T) value); }

    public Comparable<?> value(int number, int index) { 
        int w = where[index];
        // only the last five bits count when shifting
        return (Comparable<?>) values[(w >>> 16) + (number >> w & (1 << (w >> 8 & 31)) - 1)];
    }

    /** The state with one value changed. {@code place} has to be one that the property has. */
    public Object with(int number, int index, int place) {
        int w = where[index];
        int other = number & ~((1 << (w >> 8 & 31)) - 1 << w) | place << w;
        return few == null ? states[other] : few.get(other);
    }

    /** The place of a property in this block's list, or -1. */
    public int index(Object property) {
        Property<?>[] all = properties;
        for (int i = 0; i < all.length; i++) if (all[i] == property) return i;
        return -1;
    }

    /** The values of a state in the order of {@link #properties}. */
    public Object[] values(int number) {
        Object[] found = new Object[properties.length];
        for (int i = 0; i < found.length; i++) found[i] = value(number, i);
        return found;
    }
}
