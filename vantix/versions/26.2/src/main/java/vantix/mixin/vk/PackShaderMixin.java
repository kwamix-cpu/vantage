package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.opengl.GlProgram;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vulkan.glsl.GlslCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantix.pack.Lines;
import vantix.vk.Words;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** Shaders of resource packs that drivers take and the compiler doesn't. See {@link Lines} and {@link Words}. */
@Mixin(GlslCompiler.class)
public abstract class PackShaderMixin {
    @ModifyVariable(method = "createIntermediary", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private String vantix$lines(String source) { return Lines.join(source); }

    @WrapOperation(method = "createIntermediary", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/shaderc/Shaderc;shaderc_compile_into_spv(JLjava/nio/ByteBuffer;ILjava/nio/ByteBuffer;Ljava/nio/ByteBuffer;J)J"))
    private long vantix$words(long compiler, ByteBuffer source, int kind, ByteBuffer name, ByteBuffer start, long options, Operation<Long> compile) {
        return Words.compile(options, o -> compile.call(compiler, source, kind, name, start, o));
    }

    /** What the game has for every shader works in one that doesn't say it uses it, as it does with OpenGL. */
    @ModifyExpressionValue(method = "addToBindGroup", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/BindGroupLayout;flattenUniforms(Ljava/util/List;)Ljava/util/List;", ordinal = 0))
    private static List<BindGroupLayout.UniformDescription> vantix$given(List<BindGroupLayout.UniformDescription> uniforms) {
        List<BindGroupLayout.UniformDescription> all = new ArrayList<>(uniforms);
        for (String name : GlProgram.BUILT_IN_UNIFORMS)
            if (uniforms.stream().noneMatch(u -> u.name().equals(name))) all.add(new BindGroupLayout.UniformDescription(name, UniformType.UNIFORM_BUFFER));
        return all;
    }
}
