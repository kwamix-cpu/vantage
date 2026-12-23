package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A block side that fills its whole square is the game's own full cube, which every later check knows at a glance. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class FullFaceMixin {
    @ModifyExpressionValue(method = "initCache", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/VoxelShape;getFaceShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private VoxelShape vantix$known(VoxelShape face) {
        if (face == Shapes.block() || face.isEmpty()) return face;
        for (Direction.Axis a : Direction.Axis.VALUES) if (face.min(a) > 1e-7 || face.max(a) < 1 - 1e-7) return face;
        return Block.isShapeFullBlock(face) ? Shapes.block() : face;
    }
}
