package vantix.mixin.with.polytone;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Polytone goes on using the fluid colours of packs that aren't on anymore. */
@Pseudo
@Mixin(targets = {"net.mehvahdjukaar.polytone.content.fluid.FluidPropertiesManager", "net.mehvahdjukaar.polytone.fluid.FluidPropertiesManager"}, remap = false)
public abstract class PolytoneFluidMixin {
    @Shadow private Map<?, ?> extraModifiers, extraImages;

    @Inject(method = "resetWithLevel", at = @At("HEAD"), require = 0, remap = false)
    private void vantix$none(boolean leaving, CallbackInfo ci) { extraModifiers = extraImages = Map.of(); }
}
