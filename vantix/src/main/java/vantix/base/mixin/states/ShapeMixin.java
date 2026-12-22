package vantix.base.mixin.states;

import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import vantix.memory.ShapePool;

@Mixin(VoxelShape.class)
public abstract class ShapeMixin implements ShapePool.Insides {
    @Mutable @Shadow @Final protected DiscreteVoxelShape shape;
    @Shadow private VoxelShape @Nullable [] faces;

    @Override public DiscreteVoxelShape vantix$cells() { return shape; }

    @Override public VoxelShape @Nullable [] vantix$faces() { return faces; }

    @Override
    public void vantix$set(DiscreteVoxelShape cells, VoxelShape @Nullable [] faces) {
        shape = cells;
        this.faces = faces;
    }
}
