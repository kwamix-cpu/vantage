package vantix.mixin;

import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.perf.StatesAtOnce;

/** While the game makes its blocks, their states are put aside for {@link StatesAtOnce}. */
@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 500)
public abstract class StatesAtOnceMixin {
    @Inject(method = "initCache", at = @At("HEAD"), cancellable = true)
    private void vantix$later(CallbackInfo ci) {
        if (StatesAtOnce.later((BlockBehaviour.BlockStateBase) (Object) this)) ci.cancel();
    }
}
