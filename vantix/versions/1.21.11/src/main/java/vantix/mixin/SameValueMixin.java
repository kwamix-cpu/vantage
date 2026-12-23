package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.opengl.GlRenderPass;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.HashMap;

/** Values that a pass already has are told to OpenGL again with the next draw. One that didn't change needn't be. */
@Mixin(GlRenderPass.class)
public abstract class SameValueMixin {
    @Shadow @Final protected HashMap<String, GpuBufferSlice> uniforms;

    @WrapMethod(method = "setUniform(Ljava/lang/String;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V")
    private void vantix$changed(String name, GpuBufferSlice value, Operation<Void> set) {
        if (!value.equals(uniforms.get(name))) set.call(name, value);
    }
}
