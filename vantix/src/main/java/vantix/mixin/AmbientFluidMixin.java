package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Drips, bubbles and other small things around you look at over a thousand blocks a tick. The block already tells its water, so there is no second look. */
@Mixin(ClientLevel.class)
public abstract class AmbientFluidMixin {
    @WrapOperation(method = "doAnimateTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private FluidState vantix$fluid(ClientLevel level, BlockPos pos, Operation<FluidState> look, @Local(ordinal = 0) BlockState state) {
        return level.isDebug() ? look.call(level, pos) : state.getFluidState();
    }
}
