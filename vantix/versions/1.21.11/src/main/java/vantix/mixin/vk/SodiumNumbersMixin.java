package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformBool;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformFloat;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformFloat2v;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformFloat3v;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformFloat4v;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformInt;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformMatrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vulkan.Gpu;
import vantix.vulkan.SodiumProgram;

import java.nio.FloatBuffer;

/** The numbers Sodium and mods for it set for their shaders. Each of these classes only has some of the calls. */
@Mixin(value = {GlUniformBool.class, GlUniformInt.class, GlUniformFloat.class, GlUniformFloat2v.class, GlUniformFloat3v.class, GlUniformFloat4v.class, GlUniformMatrix4f.class}, remap = false)
public abstract class SodiumNumbersMixin {
    private static final String GL = "Lorg/lwjgl/opengl/GL30C;";

    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = GL + "glUniform1i(II)V"), require = 0)
    private void vantix$whole(int index, int value, Operation<Void> original) {
        if (Gpu.now() == null) original.call(index, value);
        else SodiumProgram.number(index, value);
    }

    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = GL + "glUniform1f(IF)V"), require = 0)
    private void vantix$one(int index, float a, Operation<Void> original) {
        if (Gpu.now() == null) original.call(index, a);
        else SodiumProgram.numbers(index, a);
    }

    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = GL + "glUniform2f(IFF)V"), require = 0)
    private void vantix$two(int index, float a, float b, Operation<Void> original) {
        if (Gpu.now() == null) original.call(index, a, b);
        else SodiumProgram.numbers(index, a, b);
    }

    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = GL + "glUniform3f(IFFF)V"), require = 0)
    private void vantix$three(int index, float a, float b, float c, Operation<Void> original) {
        if (Gpu.now() == null) original.call(index, a, b, c);
        else SodiumProgram.numbers(index, a, b, c);
    }

    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = GL + "glUniform4f(IFFFF)V"), require = 0)
    private void vantix$four(int index, float a, float b, float c, float d, Operation<Void> original) {
        if (Gpu.now() == null) original.call(index, a, b, c, d);
        else SodiumProgram.numbers(index, a, b, c, d);
    }

    @WrapOperation(method = "*", at = {@At(value = "INVOKE", target = GL + "glUniform2fv(I[F)V"), @At(value = "INVOKE", target = GL + "glUniform3fv(I[F)V"),
            @At(value = "INVOKE", target = GL + "glUniform4fv(I[F)V")}, require = 0)
    private void vantix$some(int index, float[] all, Operation<Void> original) {
        if (Gpu.now() == null) original.call(index, all);
        else SodiumProgram.numbers(index, all);
    }

    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = GL + "glUniformMatrix4fv(IZLjava/nio/FloatBuffer;)V"), require = 0)
    private void vantix$matrix(int index, boolean turned, FloatBuffer all, Operation<Void> original) {
        if (Gpu.now() == null) original.call(index, turned, all);
        else SodiumProgram.numbers(index, all);
    }
}
