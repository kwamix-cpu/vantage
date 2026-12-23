package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.Passes;

import java.util.HashMap;
import java.util.function.BiConsumer;

/** The game sets the same pipeline, textures and buffers for one draw after the other. Shader mods change them underneath, so not with those. */
@Mixin(FrontendRenderPass.class)
public abstract class SamePipelineMixin {
    @Shadow @Final private RenderPassBackend backend;
    @Shadow private FrontendRenderPipeline boundPipeline;
    @Shadow private boolean constantsPushed;
    @Shadow private boolean isClosed;

    @Unique private boolean vantix$same;

    @WrapMethod(method = "setPipeline")
    private void vantix$once(CompiledRenderPipeline pipeline, Operation<Void> set) {
        if (Passes.SHADERS || pipeline != boundPipeline || pipeline == null) set.call(pipeline);
        else constantsPushed = false;
    }

    /** It only has to go to the card, as it's written down already. */
    @WrapOperation(method = "setPipeline", at = @At(value = "INVOKE", target = "Ljava/util/HashMap;forEach(Ljava/util/function/BiConsumer;)V"))
    private void vantix$all(HashMap<String, Object> all, BiConsumer<String, Object> set, Operation<Void> each) {
        if (isClosed) return;
        var places = boundPipeline.uniformIndices();
        all.forEach((name, value) -> {
            int place = places.getOrDefault(name, -1);
            if (place >= 0) backend.setUniform(place, value);
        });
    }

    @ModifyExpressionValue(method = "setUniform(Ljava/lang/String;Ljava/lang/Object;)V", at = @At(value = "INVOKE", target = "Ljava/util/HashMap;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object vantix$compare(Object before, @Local(argsOnly = true) Object value) {
        vantix$same = !Passes.SHADERS && value.equals(before);
        return before;
    }

    /** What's set on a pass that's over would end up in the next one. */
    @WrapWithCondition(method = "setUniform(Ljava/lang/String;Ljava/lang/Object;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/api/RenderPassBackend;setUniform(ILjava/lang/Object;)V"))
    private boolean vantix$changed(RenderPassBackend to, int place, Object value) { return !isClosed && (value == null || !vantix$same); }

    @WrapWithCondition(method = "setPipeline", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/api/RenderPassBackend;setPipeline(Lcom/mojang/renderpearl/backend/api/BackendRenderPipeline;)V"))
    private boolean vantix$open(RenderPassBackend to, BackendRenderPipeline pipeline) { return !isClosed; }
}
