package vantix.mixin;

import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.Moving;

@Mixin(SpriteContents.AnimationState.class)
public abstract class MovingStateMixin implements Moving.State {
    @Shadow private boolean isDirty;
    @Unique private Moving vantix$of;
    @Unique private boolean vantix$old, vantix$hidden;

    @Override public void vantix$of(Moving of) { vantix$of = of; }

    @Inject(method = "tick", at = @At("TAIL"))
    private void vantix$onlySeen(CallbackInfo ci) {
        if (vantix$of == null) return;
        if (vantix$hidden = !vantix$of.vantix$shown()) {
            vantix$old |= isDirty;
            isDirty = false;
        } else if (vantix$old) {
            isDirty = true;
            vantix$old = false;
        }
    }

    @Inject(method = "needsToDraw", at = @At("HEAD"), cancellable = true)
    private void vantix$hidden(CallbackInfoReturnable<Boolean> cir) { if (vantix$hidden) cir.setReturnValue(false); }
}
