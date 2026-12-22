package vantage.mixin;

import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.config.Extras;
import vantage.tweaks.Visuals;

/** Leaves grass and ferns out of the world you see. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class FoliageMixin {
    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$hide(CallbackInfoReturnable<RenderShape> cir) {
        if (Extras.World.FOLIAGE.on() && Visuals.hidden((BlockState) (Object) this)) cir.setReturnValue(RenderShape.INVISIBLE);
    }
}
