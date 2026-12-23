package vantix.mixin;

import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.Moving;

@Mixin(SpriteContents.class)
public abstract class MovingMixin implements Moving {
    @Unique private int vantix$left;

    @Override public void vantix$seen() { if (vantix$left != LASTS) vantix$left = LASTS; }

    @Override public boolean vantix$shown() { return vantix$left > 0 && vantix$left-- > 0; }

    @Inject(method = "createAnimationState", at = @At("RETURN"))
    private void vantix$knowIt(CallbackInfoReturnable<SpriteContents.AnimationState> cir) {
        if (cir.getReturnValue() != null) ((State) cir.getReturnValue()).vantix$of(this);
    }
}
