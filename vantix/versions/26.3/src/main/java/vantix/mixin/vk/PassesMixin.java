package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTexture;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkRenderingInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.vk.Bound;
import vantix.vk.Passes;
import vantix.vk.Rendering;

import java.nio.ByteBuffer;

/** See {@link Passes}. */
@Mixin(VulkanCommandEncoder.class)
public abstract class PassesMixin implements Passes.Host {
    @Shadow @Final private VulkanDevice device;
    @Shadow private VkCommandBuffer currentCommandBuffer;
    @Shadow private VulkanRenderPass currentRenderPass;

    @Shadow protected abstract VkCommandBuffer commandBuffer();
    @Shadow protected abstract void endCommandBuffer();
    @Shadow protected abstract void clearColorTextureUnsynced(MemoryStack stack, GpuTexture texture, Vector4fc color);
    @Shadow public abstract void clearDepthTextureUnsynced(MemoryStack stack, GpuTexture texture, double depth);

    @Unique private Passes vantix$passes;

    @Override
    public Passes vantix$passes() {
        if (vantix$passes == null) vantix$passes = new Passes((VulkanCommandEncoder) (Object) this, device);
        return vantix$passes;
    }

    @Override public VkCommandBuffer vantix$commands() { return commandBuffer(); }
    @Override public VkCommandBuffer vantix$now() { return currentCommandBuffer; }
    @Override public VulkanRenderPass vantix$pass() { return currentRenderPass; }
    @Override public void vantix$pass(VulkanRenderPass pass) { currentRenderPass = pass; }

    @Override
    public void vantix$clear(MemoryStack stack, GpuTexture texture, Vector4fc color, double depth) {
        if (color != null) clearColorTextureUnsynced(stack, texture, color);
        else clearDepthTextureUnsynced(stack, texture, depth);
    }

    @WrapMethod(method = "commandBuffer")
    private VkCommandBuffer vantix$before(Operation<VkCommandBuffer> commands) {
        if (Passes.ON) vantix$passes().beforeCommand();
        return commands.call();
    }

    @Inject(method = "endCommandBuffer", at = @At("HEAD"))
    private void vantix$beforeEnd(CallbackInfo ci) { if (Passes.ON && currentRenderPass == null) vantix$passes().beforeEnd(); }

    @Inject(method = "allocateAndBeginTransientCommandBuffer", at = @At("HEAD"))
    private void vantix$new(CallbackInfoReturnable<VkCommandBuffer> cir) { Bound.forget(); }

    /** The game closes with commands that were never sent, which Vulkan doesn't allow. */
    @Inject(method = "destroy", at = @At("HEAD"))
    private void vantix$close(CallbackInfo ci) { if (currentRenderPass == null) endCommandBuffer(); }

    @Inject(method = "submit", at = @At("HEAD"))
    private void vantix$sent(CallbackInfo ci) { Rendering.sent(device); }

    @WrapOperation(method = {"clearColorTexture", "clearColorAndDepthTextures(Lcom/mojang/renderpearl/api/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/renderpearl/api/textures/GpuTexture;D)V"}, at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;clearColorTextureUnsynced(Lorg/lwjgl/system/MemoryStack;Lcom/mojang/renderpearl/api/textures/GpuTexture;Lorg/joml/Vector4fc;)V"))
    private void vantix$laterColor(VulkanCommandEncoder encoder, MemoryStack stack, GpuTexture texture, Vector4fc color, Operation<Void> clear) {
        if (Passes.ON) vantix$passes().clear(texture, color, 0.0);
        else clear.call(encoder, stack, texture, color);
    }

    @WrapOperation(method = {"clearDepthTexture", "clearColorAndDepthTextures(Lcom/mojang/renderpearl/api/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/renderpearl/api/textures/GpuTexture;D)V"}, at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;clearDepthTextureUnsynced(Lorg/lwjgl/system/MemoryStack;Lcom/mojang/renderpearl/api/textures/GpuTexture;D)V"))
    private void vantix$laterDepth(VulkanCommandEncoder encoder, MemoryStack stack, GpuTexture texture, double depth, Operation<Void> clear) {
        if (Passes.ON) vantix$passes().clear(texture, null, depth);
        else clear.call(encoder, stack, texture, depth);
    }

    @WrapWithCondition(method = {"clearColorTexture", "clearDepthTexture", "clearColorAndDepthTextures(Lcom/mojang/renderpearl/api/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/renderpearl/api/textures/GpuTexture;D)V"}, at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;memoryBarrier(Lorg/lwjgl/system/MemoryStack;)V"))
    private boolean vantix$noWait(VulkanCommandEncoder encoder, MemoryStack stack) { return !Passes.ON; }

    @WrapMethod(method = "createRenderPass")
    private RenderPassBackend vantix$start(RenderPassDescriptor onto, Operation<RenderPassBackend> start) {
        if (!Passes.ON) return start.call(onto);
        vantix$passes().start(onto);
        try {
            return start.call(onto);
        } finally {
            vantix$passes().started(onto);
        }
    }

    @WrapOperation(method = "createRenderPass", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRDynamicRendering;vkCmdBeginRenderingKHR(Lorg/lwjgl/vulkan/VkCommandBuffer;Lorg/lwjgl/vulkan/VkRenderingInfo;)V"))
    private void vantix$begin(VkCommandBuffer commands, VkRenderingInfo what, Operation<Void> begin, RenderPassDescriptor onto) {
        if (Passes.ON) vantix$passes().begin(commands, what, onto);
        else Rendering.begin(device, commands, what, onto);
    }

    @WrapMethod(method = "submitRenderPass")
    private void vantix$leave(Operation<Void> end) { if (!Passes.ON || !vantix$passes().leave()) end.call(); }

    @WrapOperation(method = "submitRenderPass", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRDynamicRendering;vkCmdEndRenderingKHR(Lorg/lwjgl/vulkan/VkCommandBuffer;)V"))
    private void vantix$end(VkCommandBuffer commands, Operation<Void> end) { Rendering.end(commands); }

    @WrapMethod(method = "writeToBuffer")
    private void vantix$write(GpuBufferSlice into, ByteBuffer what, Operation<Void> write) {
        if (!Passes.ON) {
            write.call(into, what);
            return;
        }
        vantix$passes().copy(((VulkanGpuBuffer) into.buffer()).vkBuffer(), into.offset(), what.remaining(), 0L, 0L);
        try {
            write.call(into, what);
        } finally {
            vantix$passes().copyDone();
        }
    }

    @WrapMethod(method = "copyToBuffer")
    private void vantix$copy(GpuBufferSlice from, GpuBufferSlice into, Operation<Void> copy) {
        if (!Passes.ON) {
            copy.call(from, into);
            return;
        }
        vantix$passes().copy(((VulkanGpuBuffer) into.buffer()).vkBuffer(), into.offset(), from.length(), ((VulkanGpuBuffer) from.buffer()).vkBuffer(), from.offset());
        try {
            copy.call(from, into);
        } finally {
            vantix$passes().copyDone();
        }
    }

    @WrapWithCondition(method = {"writeToBuffer", "copyToBuffer"}, at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;memoryBarrier(Lorg/lwjgl/system/MemoryStack;)V"))
    private boolean vantix$copied(VulkanCommandEncoder encoder, MemoryStack stack) {
        if (Passes.ON) vantix$passes().copied();
        return !Passes.ON;
    }

    @WrapOperation(method = "memoryBarrier(Lorg/lwjgl/vulkan/VkCommandBuffer;Lorg/lwjgl/system/MemoryStack;)V", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRSynchronization2;vkCmdPipelineBarrier2KHR(Lorg/lwjgl/vulkan/VkCommandBuffer;Lorg/lwjgl/vulkan/VkDependencyInfo;)V"))
    private static void vantix$barrier(VkCommandBuffer commands, org.lwjgl.vulkan.VkDependencyInfo what, Operation<Void> barrier) { Rendering.barrier(commands, what); }

    @WrapOperation(method = {"writeTimestamp", "getTimestampNow"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRSynchronization2;vkCmdWriteTimestamp2KHR(Lorg/lwjgl/vulkan/VkCommandBuffer;JJI)V"))
    private void vantix$time(VkCommandBuffer commands, long stage, long into, int at, Operation<Void> time) { Rendering.time(commands, stage, into, at); }
}
