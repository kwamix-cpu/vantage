package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.vulkan.glsl.GlslCompiler;
import com.mojang.blaze3d.vulkan.glsl.IntermediaryShaderModule;
import com.mojang.blaze3d.vulkan.glsl.ShaderCompileException;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import vantix.draw.ShaderStore;

import java.nio.ByteBuffer;

/** See {@link ShaderStore}. */
@Mixin(GlslCompiler.class)
public abstract class ShaderStoreMixin {
    @WrapMethod(method = "createIntermediary")
    private IntermediaryShaderModule vantix$kept(String file, String source, ShaderType type, Operation<IntermediaryShaderModule> translate) throws ShaderCompileException {
        ShaderStore store = ShaderStore.game();
        ByteBuffer name = ShaderStore.name(file, type, source), kept = store.find(name);
        if (kept != null) {
            try {
                return IntermediaryShaderModule.createFromSpirv(file, kept);
            } catch (ShaderCompileException e) {
                MemoryUtil.memFree(kept);
            }
        }
        IntermediaryShaderModule made = translate.call(file, source, type);
        if (made.spirv() != null) store.keep(name, made.spirv());
        return made;
    }
}
