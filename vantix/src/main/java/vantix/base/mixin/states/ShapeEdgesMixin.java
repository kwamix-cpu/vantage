package vantix.base.mixin.states;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import vantix.memory.ShapePool;

@Mixin(ArrayVoxelShape.class)
public abstract class ShapeEdgesMixin implements ShapePool.Edges {
    @Mutable @Shadow @Final private DoubleList xs;
    @Mutable @Shadow @Final private DoubleList ys;
    @Mutable @Shadow @Final private DoubleList zs;

    @Override
    public void vantix$edges(DoubleList x, DoubleList y, DoubleList z) {
        xs = x;
        ys = y;
        zs = z;
    }
}
