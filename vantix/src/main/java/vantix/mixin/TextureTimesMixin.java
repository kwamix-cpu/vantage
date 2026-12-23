package vantix.mixin;

import net.minecraft.client.renderer.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.TextureTimes;

/** See {@link TextureTimes}. */
@Mixin(TextureManager.class)
public abstract class TextureTimesMixin {
    @Inject(method = {"register(Lnet/minecraft/resources/Identifier;Lnet/minecraft/client/renderer/texture/AbstractTexture;)V", "release", "close"}, at = {@At("HEAD"), @At("RETURN")})
    private void vantix$changed(CallbackInfo ci) { TextureTimes.changes++; }

    /** See {@link vantix.hud.MovingItems}. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void vantix$step(CallbackInfo ci) { vantix.hud.MovingItems.steps++; }
}
