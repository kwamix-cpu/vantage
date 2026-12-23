package vantix.terrain;

import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.Direction;

/** A part of a block's model: the faces that go away behind each side, and those that don't last. */
public final class Part {
    private static final Direction[] ALL = Direction.values();
    static final Side[] NONE = {};
    final Side[][] sides = new Side[7][];
    final boolean smooth;

    private Part(BlockStateModelPart from) {
        for (int i = 0; i < 7; i++) {
            var quads = from.getQuads(i == 6 ? null : ALL[i]);
            sides[i] = quads.isEmpty() ? NONE : quads.stream().map(Side::of).toArray(Side[]::new);
        }
        smooth = from.useAmbientOcclusion();
    }

    /** What keeps the part of a model it was made from. */
    public interface Keeper {
        Part vantix$part();

        void vantix$part(Part part);
    }

    static Part of(BlockStateModelPart from) {
        if (!(from instanceof Keeper k)) return new Part(from);
        Part p = k.vantix$part();
        if (p == null) k.vantix$part(p = new Part(from));
        return p;
    }
}
