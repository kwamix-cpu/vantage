package vantix.mixin;

import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.look.Movement;

/** A texture that's told to stand still keeps the picture it has, and isn't drawn again. */
@Mixin(SpriteContents.AnimationState.class)
public abstract class MovementStateMixin implements Movement.Moves {
    @Shadow private boolean isDirty;
    @Unique private Movement vantix$what = Movement.OTHER;
    /** The first picture has to be drawn even if it never moves. */
    @Unique private boolean vantix$drawn;

    @Override public void vantix$is(Movement what) { vantix$what = what; }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void vantix$stand(CallbackInfo ci) {
        if (vantix$what.on()) return;
        if (vantix$drawn) isDirty = false;
        ci.cancel();
    }

    @Inject(method = "needsToDraw", at = @At("HEAD"), cancellable = true)
    private void vantix$still(CallbackInfoReturnable<Boolean> cir) {
        if (!vantix$what.on()) cir.setReturnValue(isDirty);
    }

    @Inject(method = "drawToAtlas", at = @At("TAIL"))
    private void vantix$drawn(CallbackInfo ci) { vantix$drawn = true; }
}
