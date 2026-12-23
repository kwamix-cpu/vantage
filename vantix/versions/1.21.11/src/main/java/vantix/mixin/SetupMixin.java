package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.opengl.GlCommandEncoder;
import com.mojang.blaze3d.opengl.GlProgram;
import com.mojang.blaze3d.opengl.GlRenderPass;
import com.mojang.blaze3d.opengl.Uniform;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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

    /** Sodium for this version draws the ground itself, in the middle of the game's rounds, and doesn't tell the game. */
    @Unique private static final boolean vantix$SODIUM = FabricLoader.getInstance().isModLoaded("sodium");

    @Inject(method = {"executeDraw", "executeDrawMultiple"}, at = @At("HEAD"))
    private void vantix$sodium(CallbackInfo ci) { if (vantix$SODIUM) Told.forgetArrays(); }

    @Inject(method = "createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalInt;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/blaze3d/systems/RenderPass;", at = @At("HEAD"))
    private void vantix$start(CallbackInfoReturnable<?> cir) { Told.start(); }

    @Inject(method = "finishRenderPass", at = @At("HEAD"))
    private void vantix$end(CallbackInfo ci) { Told.end(); }

    @WrapOperation(method = "trySetup", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/opengl/GlProgram;getUniforms()Ljava/util/Map;", ordinal = 1))
    private Map<String, Uniform> vantix$changed(GlProgram program, Operation<Map<String, Uniform>> all, GlRenderPass pass, Collection<String> own) {
        return Told.changed(all.call(program), pass.dirtyUniforms, pass, program);
    }

    @Inject(method = "trySetup", at = @At("RETURN"))
    private void vantix$ready(GlRenderPass pass, Collection<String> own, CallbackInfoReturnable<Boolean> cir) { if (cir.getReturnValueZ()) Told.ready(pass, lastProgram); }

    /** Each of these draws puts numbers of its own in place without a note, and the next draw would read the last one's. */
    @Inject(method = "executeDrawMultiple", at = @At("RETURN"))
    private void vantix$own(CallbackInfo ci, @Local(argsOnly = true) GlRenderPass pass) { pass.dirtyUniforms.addAll(pass.uniforms.keySet()); }
}
