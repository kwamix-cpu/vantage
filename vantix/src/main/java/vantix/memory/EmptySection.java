package vantix.memory;

import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;

/** One empty piece of chunk for everything that needs one but never changes it. */
public final class EmptySection {
    private record One(PalettedContainerFactory factory, LevelChunkSection section) {}

    private static volatile One last;

    private EmptySection() {}

    public static LevelChunkSection of(PalettedContainerFactory factory) {
        One one = last;
        if (one == null || one.factory != factory) last = one = new One(factory, new LevelChunkSection(factory));
        return one.section;
    }
}
