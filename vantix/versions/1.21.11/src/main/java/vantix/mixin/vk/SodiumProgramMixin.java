package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.textures.GpuSampler;
import net.caffeinemc.mods.sodium.client.gl.attribute.GlVertexFormat;
import net.caffeinemc.mods.sodium.client.gl.shader.GlProgram;
import net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkFogMode;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderOptions;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vulkan.Gpu;
import vantix.vulkan.SodiumProgram;

/** Sodium's shaders and where it draws to, with Vulkan. */
@Mixin(value = ShaderChunkRenderer.class, remap = false)
public abstract class SodiumProgramMixin {
    @Shadow @Final protected ChunkVertexType vertexType;
    @Shadow @Final protected GlVertexFormat vertexFormat;
    @Shadow protected GlProgram<ChunkShaderInterface> activeProgram;

    @Shadow protected abstract GlProgram<ChunkShaderInterface> compileProgram(ChunkShaderOptions options);

    @WrapMethod(method = "createShader")
    private GlProgram<ChunkShaderInterface> vantix$shader(String path, ChunkShaderOptions options, Operation<GlProgram<ChunkShaderInterface>> original) {
        return Gpu.now() == null ? original.call(path, options) : SodiumProgram.make(path, options, vertexFormat.getShaderBindings());
    }

    @Inject(method = "begin", at = @At("HEAD"), cancellable = true)
    private void vantix$start(TerrainRenderPass pass, FogParameters fog, GpuSampler look, CallbackInfo ci) {
        if (Gpu.now() == null) return;
        ci.cancel();
        activeProgram = compileProgram(new ChunkShaderOptions(ChunkFogMode.SMOOTH, pass, vertexType));
        ((SodiumProgram) activeProgram).start(pass.getTarget());
        activeProgram.getInterface().setupState(pass, fog, look);
    }
}
