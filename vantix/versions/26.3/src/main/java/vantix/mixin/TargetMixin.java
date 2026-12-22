package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After each draw the game goes back to drawing to the window, mostly only to turn to the same picture again: here it stays. */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlCommandEncoder")
public abstract class TargetMixin {
    @WrapWithCondition(method = "submitRenderPass", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/opengl/GlStateManager;_glBindFramebuffer(II)V"), require = 0)
    private boolean vantix$stay(int target, int framebuffer) { return false; }

    @Inject(method = "presentTexture", at = @At("HEAD"))
    private void vantix$window(CallbackInfo ci) { GlStateManager._glBindFramebuffer(36160, 0); }
}
