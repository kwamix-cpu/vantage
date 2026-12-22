package vantix.mixin;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.Moving;

/** Whoever asks where on the atlas a texture is, is about to draw it. */
@Mixin(TextureAtlasSprite.class)
public abstract class MovingSpriteMixin {
    @Shadow @Final private SpriteContents contents;
    @Unique private Moving vantix$moving;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$moves(CallbackInfo ci) { vantix$moving = contents.isAnimated() ? (Moving) contents : null; }

    @Inject(method = {"getU0", "getU"}, at = @At("HEAD"))
    private void vantix$seen(CallbackInfoReturnable<Float> cir) { if (vantix$moving != null) vantix$moving.vantix$seen(); }
}
