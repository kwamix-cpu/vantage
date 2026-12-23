package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import it.unimi.dsi.fastutil.objects.ReferenceList;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkViewport;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vk.Bound;
import vantix.vk.Passes;
import vantix.vk.Rendering;
import vantix.vk.SetKind;

import java.nio.ByteBuffer;
import java.util.List;

/** See {@link Bound}, and {@link Passes#looksAt}. */
@Mixin(VulkanRenderPass.class)
public abstract class BoundMixin {
    @Shadow @Final private VulkanDevice device;
    @Shadow @Final private VulkanCommandEncoder encoder;
    @Shadow @Final private VkCommandBuffer commandBuffer;
    @Shadow protected VulkanRenderPipeline pipeline;
    @Shadow private boolean anyDescriptorDirty;
    @Shadow @Final protected ReferenceList<Object> uniforms;

    @WrapWithCondition(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCmdSetViewport(Lorg/lwjgl/vulkan/VkCommandBuffer;ILorg/lwjgl/vulkan/VkViewport$Buffer;)V"))
    private boolean vantix$view(VkCommandBuffer commands, int first, VkViewport.Buffer to) { return Bound.view(commands, to); }

    @WrapWithCondition(method = "setScissor", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCmdSetScissor(Lorg/lwjgl/vulkan/VkCommandBuffer;ILorg/lwjgl/vulkan/VkRect2D$Buffer;)V"))
    private static boolean vantix$cut(VkCommandBuffer commands, int first, VkRect2D.Buffer to) { return Bound.cut(commands, to); }

    @WrapWithCondition(method = "setPipeline", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCmdBindPipeline(Lorg/lwjgl/vulkan/VkCommandBuffer;IJ)V"))
    private boolean vantix$pipeline(VkCommandBuffer commands, int point, long next) { return Bound.pipeline(commands, next); }

    @WrapMethod(method = "setVertexBuffer")
    private void vantix$vertices(int slot, GpuBufferSlice from, Operation<Void> set) {
        if (from != null) Bound.vertices(commandBuffer, slot, ((VulkanGpuBuffer) from.buffer()).vkBuffer(), from.offset());
    }

    @WrapWithCondition(method = "setIndexBuffer", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCmdBindIndexBuffer(Lorg/lwjgl/vulkan/VkCommandBuffer;JJI)V"))
    private boolean vantix$indices(VkCommandBuffer commands, long buffer, long at, int kind) { return Bound.indices(commands, buffer, at, kind); }

    @WrapWithCondition(method = "pushConstants", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCmdPushConstants(Lorg/lwjgl/vulkan/VkCommandBuffer;JIILjava/nio/ByteBuffer;)V"))
    private boolean vantix$numbers(VkCommandBuffer commands, long layout, int stages, int at, ByteBuffer what) { return !Bound.numbers(commands, layout, stages, at, what); }

    @WrapOperation(method = "writeTimestamp", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRSynchronization2;vkCmdWriteTimestamp2KHR(Lorg/lwjgl/vulkan/VkCommandBuffer;JJI)V"))
    private void vantix$time(VkCommandBuffer commands, long stage, long into, int at, Operation<Void> time) { Rendering.time(commands, stage, into, at); }

    @Inject(method = "setUniform", at = @At("HEAD"))
    private void vantix$looksAt(int index, Object value, CallbackInfo ci) {
        if (Passes.ON && value instanceof TextureViewAndSampler texture) ((Passes.Host) encoder).vantix$passes().looksAt(texture.view());
    }

    @WrapMethod(method = "pushDescriptors")
    private void vantix$send(Operation<Void> send) { if (anyDescriptorDirty && !(Bound.ON && pipeline != null && vantix$send())) send.call(); }

    /** False if something is missing, which the game has its own words for. */
    @Unique
    private boolean vantix$send() {
        List<BindGroupLayout.UniformDescription> all = pipeline.uniforms();
        int count = all.size();
        if (!Bound.start(commandBuffer, pipeline.pipelineLayout(), count)) return false;
        boolean any = false;
        for (int i = 0; i < count; i++) {
            Object value = uniforms.get(i);
            if (value == null) return false;
            if (value instanceof TextureViewAndSampler texture && Bound.gone(commandBuffer, texture.view())) return true;
            any |= Bound.differs(i, value);
        }
        int changed = 0;
        for (int i = 0; any && i < count; i++) {
            Object value = uniforms.get(i);
            if (!Bound.wantsAll() && !Bound.differs(i, value)) continue;
            if (value instanceof TextureViewAndSampler texture) Bound.texture(changed++, i, value, ((VulkanGpuTextureView) texture.view()).vkImageView(), ((VulkanGpuSampler) texture.sampler()).vkSampler());
            else if (all.get(i).gpuFormat() != null) Bound.numbers(changed++, i, (GpuBufferSlice) value, VulkanConst.toVk(all.get(i).gpuFormat()), device, encoder);
            else Bound.buffer(changed++, i, (GpuBufferSlice) value);
        }
        Bound.send(commandBuffer, changed, ((SetKind) (Object) pipeline).vantix$setKind(), device);
        anyDescriptorDirty = false;
        return true;
    }
}
