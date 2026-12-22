package vantix.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

/** What building a chunk asks about a block over and over, worked out once and kept as bits with the block. */
public interface Facts {
    int KNOWN = 1, SOLID = 2, ENTITY = 4, FLUID = 8, MODEL = 16, LEAVES = 32, EMISSIVE = 64;
    /** Whether it has to be asked if it glows, as a block of another mod. */
    int ASK = 1024;
    /** Whether light goes past, how dark it makes the corners by it, and whether those are always the same. */
    int CLEAR = 128, DARK = 256, STEADY = 512;
    int GLOW = 12;
    /** One for each side it covers all of. */
    int COVERS = 18;
    int EMPTY = KNOWN | CLEAR | STEADY;

    int vantix$facts();

    void vantix$facts(int facts);

    static int of(BlockState s) {
        int f = ((Facts) s).vantix$facts();
        return f != 0 ? f : find(s);
    }

    private static int find(BlockState s) {
        int f = KNOWN;
        if (s.isAir()) f = EMPTY;
        else {
            if (s.isSolidRender()) f |= SOLID;
            if (s.hasBlockEntity()) f |= ENTITY;
            if (!s.getFluidState().isEmpty()) f |= FLUID;
            if (s.getRenderShape() == RenderShape.MODEL) f |= MODEL;
            if (s.getBlock() instanceof LeavesBlock) f |= LEAVES;
            boolean own = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("minecraft");
            if (!own) f |= ASK;
            else if (s.emissiveRendering(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) f |= EMISSIVE;
            f |= (s.getLightEmission() & 15) << GLOW;
            for (Direction d : Direction.values()) if (s.getFaceOcclusionShape(d) == Shapes.block()) f |= 1 << COVERS + d.ordinal();
            // blocks of other mods, and those with a shape that depends on where they are, are asked each time
            if (!s.getBlock().hasDynamicShape() && own) {
                float shade = s.getShadeBrightness(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                if (shade == .2f || shade == 1) {
                    f |= STEADY;
                    if (shade == .2f) f |= DARK;
                    if (s.getLightBlock() == 0 || !s.isViewBlocking(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) f |= CLEAR;
                }
            }
        }
        ((Facts) s).vantix$facts(f);
        return f;
    }
}
