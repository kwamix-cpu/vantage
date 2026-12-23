package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.opengl.GlCommandEncoder;
import com.mojang.blaze3d.opengl.GlProgram;
import com.mojang.blaze3d.opengl.GlRenderPass;
import com.mojang.blaze3d.opengl.Uniform;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.Told;

import java.util.Collection;
import java.util.Map;

/** Before every draw the game goes through everything a shader reads. See {@link Told}. */
@Mixin(GlCommandEncoder.class)
public abstract class SetupMixin {
    @Shadow private @Nullable GlProgram lastProgram;

    @Inject(method = "createRenderPass", at = @At("HEAD"))
    private void vantix$start(CallbackInfoReturnable<?> cir) { Told.start(); }

    @Inject(method = "submitRenderPass", at = @At("HEAD"))
    private void vantix$end(CallbackInfo ci) { Told.end(); }

    @WrapOperation(method = "trySetup", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/opengl/GlProgram;getUniforms()Ljava/util/Map;", ordinal = 1))
    private Map<String, Uniform> vantix$changed(GlProgram program, Operation<Map<String, Uniform>> all, GlRenderPass pass, Collection<String> own) {
        return Told.changed(all.call(program), pass.dirtyUniforms, pass, program);
    }

    @WrapWithCondition(method = "trySetup", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL33C;glDrawBuffers([I)V"))
    private boolean vantix$targets(int[] targets) { return Told.targets(); }

    @Inject(method = "trySetup", at = @At("RETURN"))
    private void vantix$ready(GlRenderPass pass, Collection<String> own, CallbackInfoReturnable<Boolean> cir) { if (cir.getReturnValueZ()) Told.ready(pass, lastProgram); }

    /** Each of these draws puts numbers of its own in place without a note, and the next draw would read the last one's. */
    @Inject(method = "executeDrawMultiple", at = @At("RETURN"))
    private void vantix$own(CallbackInfo ci, @Local(argsOnly = true) GlRenderPass pass) { pass.dirtyUniforms.addAll(pass.uniforms.keySet()); }
}
