package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.opengl.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Told;

/** See {@link Told}. */
@Mixin(GlStateManager.class)
public abstract class TellMixin {
    @WrapWithCondition(method = "_glBindVertexArray", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL33C;glBindVertexArray(I)V"))
    private static boolean vantix$array(int id) { return Told.array(id); }

    @WrapWithCondition(method = "_glBindBuffer", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL33C;glBindBuffer(II)V"))
    private static boolean vantix$buffer(int kind, int id) { return Told.buffer(kind, id); }

    @WrapWithCondition(method = "_scissorBox", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL33C;glScissor(IIII)V"))
    private static boolean vantix$scissor(int x, int y, int width, int height) { return Told.scissor(x, y, width, height); }

    @Inject(method = "_bindTexture", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL33C;glBindTexture(II)V"))
    private static void vantix$texture(int id, CallbackInfo ci) { Told.touch(); }

    @Inject(method = {"_glUseProgram", "_deleteTexture"}, at = @At("HEAD"))
    private static void vantix$program(int id, CallbackInfo ci) { Told.touch(); }
}
