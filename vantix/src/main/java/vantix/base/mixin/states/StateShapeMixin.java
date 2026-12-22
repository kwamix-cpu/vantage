package vantix.base.mixin.states;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.memory.ShapePool;

/** Equal shapes of blocks are kept once: see {@link ShapePool}. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class StateShapeMixin {
    @Shadow @Final private static VoxelShape[] EMPTY_OCCLUSION_SHAPES;
    @Shadow @Final private static VoxelShape[] FULL_BLOCK_OCCLUSION_SHAPES;
    @Shadow private VoxelShape occlusionShape;
    @Shadow private VoxelShape[] occlusionShapesByFace;

    @Inject(method = "initCache", at = @At("TAIL"))
    private void vantix$once(CallbackInfo ci) {
        occlusionShape = ShapePool.of(occlusionShape);
        if (occlusionShapesByFace != EMPTY_OCCLUSION_SHAPES && occlusionShapesByFace != FULL_BLOCK_OCCLUSION_SHAPES) {
            occlusionShapesByFace = ShapePool.sides(occlusionShape, occlusionShapesByFace);
        }
    }
}
