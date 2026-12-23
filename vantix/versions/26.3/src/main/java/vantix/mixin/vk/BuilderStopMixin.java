package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.backend.api.GpuDeviceBackend;
import com.mojang.renderpearl.backend.api.SpvModule;
import com.mojang.renderpearl.frontend.shaders.PipelineBuilder;
import com.mojang.renderpearl.frontend.shaders.GlslCompiler;
import net.minecraft.client.renderer.ShaderDefines;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vk.KeptPipelines;

/** Closing the game while shaders are still being translated on other threads takes the translator away from under them. */
@Mixin(PipelineBuilder.class)
public abstract class BuilderStopMixin {
    @Shadow @Final private GpuDeviceBackend backendDevice;

    @WrapOperation(method = "generateBackendCreateInfo", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/frontend/shaders/GlslCompiler;compileToSpv(Ljava/lang/String;Ljava/lang/String;Lcom/mojang/renderpearl/api/pipeline/ShaderType;Lnet/minecraft/client/renderer/ShaderDefines;Lcom/mojang/renderpearl/api/pipeline/ShaderSource;)Lcom/mojang/renderpearl/backend/api/SpvModule;"))
    private SpvModule vantix$whileOpen(GlslCompiler with, String name, String source, ShaderType type, ShaderDefines defines, ShaderSource others, Operation<SpvModule> translate) {
        if (!(backendDevice instanceof KeptPipelines.Holder device)) return translate.call(with, name, source, type, defines, others);
        return device.vantix$pipelines().whileOpen(() -> translate.call(with, name, source, type, defines, others));
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void vantix$stop(CallbackInfo ci) { if (backendDevice instanceof KeptPipelines.Holder device) device.vantix$pipelines().stop(); }
}
