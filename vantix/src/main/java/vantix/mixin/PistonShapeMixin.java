package vantix.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** A block being pushed is never a full block, and asking looked the block up in the world each time. */
@Mixin(MovingPistonBlock.class)
public abstract class PistonShapeMixin extends BaseEntityBlock {
    private PistonShapeMixin(Properties p) { super(p); }

    @Override protected boolean isCollisionShapeFullBlock(BlockState state, BlockGetter level, BlockPos pos) { return false; }
}
