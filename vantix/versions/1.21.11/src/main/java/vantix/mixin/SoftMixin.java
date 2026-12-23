package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.Soft;

/** Looks a texture through once, the first time it's asked. */
@Mixin(SpriteContents.class)
public abstract class SoftMixin implements Soft {
    @Shadow @Final private NativeImage originalImage;
    /** Its steps blend into each other, so a clear spot can become a solid one bit by bit. */
    @Unique private boolean vantix$blends;
    @Unique private Boolean vantix$soft;

    @Inject(method = "createAnimatedTexture", at = @At("HEAD"))
    private void vantix$steps(CallbackInfoReturnable<?> cir, @Local(argsOnly = true) AnimationMetadataSection steps) { vantix$blends = steps.interpolatedFrames(); }

    @Override public boolean vantix$soft() {
        if (vantix$soft == null) vantix$soft = vantix$look();
        return vantix$soft;
    }

    @Unique private boolean vantix$look() {
        if (originalImage.format() != NativeImage.Format.RGBA) return false;
        boolean clear = false, solid = false;
        for (int c : originalImage.getPixels()) {
            int a = c >>> 24;
            if (a == 0) clear = true;
            else if (a == 255) solid = true;
            else return true;
        }
        return vantix$blends && clear && solid;
    }
}
