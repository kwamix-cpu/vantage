package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.frontend.shaders.GlslCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantix.pack.Lines;
import vantix.vk.Words;

import java.nio.ByteBuffer;

/** Shaders of resource packs that drivers take and the compiler doesn't. See {@link Lines} and {@link Words}. */
@Mixin(GlslCompiler.class)
public abstract class PackShaderMixin {
    @ModifyVariable(method = "compileToSpv", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private String vantix$lines(String source) { return Lines.join(source); }

    @WrapOperation(method = "compileToSpv", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/shaderc/Shaderc;shaderc_compile_into_spv(JLjava/nio/ByteBuffer;ILjava/nio/ByteBuffer;Ljava/nio/ByteBuffer;J)J"))
    private long vantix$words(long compiler, ByteBuffer source, int kind, ByteBuffer name, ByteBuffer start, long options, Operation<Long> compile) {
        return Words.compile(options, o -> compile.call(compiler, source, kind, name, start, o));
    }
}
