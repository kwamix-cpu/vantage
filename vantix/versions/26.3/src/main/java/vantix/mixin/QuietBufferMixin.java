package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

/** Asking OpenGL if something went wrong makes the game wait for the driver. Only a big buffer can fail, for want of memory. */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlDevice")
public abstract class QuietBufferMixin {
    @Unique private static final long vantix$BIG = 1 << 20;

    @WrapWithCondition(method = "createBuffer(Ljava/util/function/Supplier;IJ)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/opengl/GlStateManager;clearGlErrors()V"))
    private boolean vantix$clear(Supplier<String> label, int usage, long size) { return size >= vantix$BIG; }

    @WrapWithCondition(method = "createBuffer(Ljava/util/function/Supplier;ILjava/nio/ByteBuffer;)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/opengl/GlStateManager;clearGlErrors()V"))
    private boolean vantix$clear(Supplier<String> label, int usage, ByteBuffer data) { return data.remaining() >= vantix$BIG; }

    @WrapOperation(method = "createBuffer(Ljava/util/function/Supplier;IJ)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/opengl/GlStateManager;_getError()I"))
    private int vantix$ask(Operation<Integer> error, Supplier<String> label, int usage, long size) { return size < vantix$BIG ? 0 : error.call(); }

    @WrapOperation(method = "createBuffer(Ljava/util/function/Supplier;ILjava/nio/ByteBuffer;)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/opengl/GlStateManager;_getError()I"))
    private int vantix$ask(Operation<Integer> error, Supplier<String> label, int usage, ByteBuffer data) { return data.remaining() < vantix$BIG ? 0 : error.call(); }
}
