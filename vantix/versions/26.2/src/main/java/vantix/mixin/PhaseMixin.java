package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game walks every list of a step of the frame to see that nothing is drawn in it. Here the step remembers if anything came in. */
@Mixin(SimpleFeatureRenderPhase.class)
public abstract class PhaseMixin {
    @Unique private boolean vantix$any;

    @Inject(method = "submit", at = @At("HEAD"))
    private void vantix$came(CallbackInfo ci) { vantix$any = true; }

    @Inject(method = "clear", at = @At("TAIL"))
    private void vantix$gone(CallbackInfo ci) { vantix$any = false; }

    @WrapMethod(method = "isEmpty")
    private boolean vantix$empty(Operation<Boolean> walk) { return !vantix$any || walk.call(); }
}
