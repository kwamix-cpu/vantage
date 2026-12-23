package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vulkan.VulkanCommandEncoder;
import com.mojang.blaze3d.vulkan.VulkanConst;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import com.mojang.blaze3d.vulkan.VulkanGpuBuffer;
import com.mojang.blaze3d.vulkan.VulkanRenderPass;
import com.mojang.blaze3d.vulkan.VulkanRenderPipeline;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vulkan.VulkanBindGroupLayout;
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

import java.util.HashMap;
import java.util.List;

/** See {@link Bound}, and {@link Passes#looksAt}. */
@Mixin(VulkanRenderPass.class)
public abstract class BoundMixin {
    @Shadow @Final private VulkanDevice device;
    @Shadow @Final private VulkanCommandEncoder encoder;
    @Shadow @Final private VkCommandBuffer commandBuffer;
    @Shadow protected VulkanRenderPipeline pipeline;
    @Shadow private boolean anyDescriptorDirty;
    @Shadow @Final protected HashMap<String, GpuBufferSlice> uniforms;
    @Shadow @Final protected HashMap<String, VulkanRenderPass.TextureViewAndSampler> textures;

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

    @WrapOperation(method = "writeTimestamp", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRSynchronization2;vkCmdWriteTimestamp2KHR(Lorg/lwjgl/vulkan/VkCommandBuffer;JJI)V"))
    private void vantix$time(VkCommandBuffer commands, long stage, long into, int at, Operation<Void> time) { Rendering.time(commands, stage, into, at); }

    @Inject(method = "bindTexture", at = @At("HEAD"))
    private void vantix$looksAt(String name, GpuTextureView view, GpuSampler sampler, CallbackInfo ci) {
        if (Passes.ON && view != null) ((Passes.Host) encoder).vantix$passes().looksAt(view);
    }

    /** The game crashes over a pipeline that didn't work out, like one from a resource pack. What's drawn with it is left out instead. */
    @Inject(method = "setPipeline", at = @At(value = "NEW", target = "java/lang/IllegalStateException"), cancellable = true)
    private void vantix$unlessBroken(CallbackInfo ci) { ci.cancel(); }

    @Inject(method = {"drawIndexed(IIIII)V", "multiDrawIndexed(Ljava/nio/IntBuffer;III)V", "drawIndexedIndirect", "multiDraw(Ljava/nio/IntBuffer;III)V", "drawIndirect"}, at = @At(value = "NEW", target = "java/lang/IllegalStateException"), cancellable = true)
    private void vantix$leaveOut(CallbackInfo ci) { if (pipeline != null) ci.cancel(); }

    @WrapMethod(method = "pushDescriptors")
    private void vantix$send(Operation<Void> send) { if (anyDescriptorDirty && !(Bound.ON && pipeline != null && vantix$send())) send.call(); }

    /** False if something is missing, which the game has its own words for. */
    @Unique
    private boolean vantix$send() {
        List<VulkanBindGroupLayout.Entry> all = pipeline.layout().entries();
        int count = all.size();
        if (!Bound.start(commandBuffer, pipeline.pipelineLayout(), count)) return false;
        boolean any = false;
        for (int i = 0; i < count; i++) {
            Object value = all.get(i).type() == VulkanBindGroupLayout.VulkanBindGroupEntryType.SAMPLED_IMAGE ? textures.get(all.get(i).name()) : uniforms.get(all.get(i).name());
            if (value == null) return false;
            if (value instanceof VulkanRenderPass.TextureViewAndSampler texture && Bound.gone(commandBuffer, texture.view())) return true;
            any |= Bound.differs(i, value);
        }
        int changed = 0;
        for (int i = 0; any && i < count; i++) {
            Object value = all.get(i).type() == VulkanBindGroupLayout.VulkanBindGroupEntryType.SAMPLED_IMAGE ? textures.get(all.get(i).name()) : uniforms.get(all.get(i).name());
            if (!Bound.wantsAll() && !Bound.differs(i, value)) continue;
            if (value instanceof VulkanRenderPass.TextureViewAndSampler texture) Bound.texture(changed++, i, value, texture.view().vkImageView(), texture.sampler().vkSampler());
            else if (all.get(i).texelBufferFormat() != null) Bound.numbers(changed++, i, (GpuBufferSlice) value, VulkanConst.toVk(all.get(i).texelBufferFormat()), device, encoder);
            else Bound.buffer(changed++, i, (GpuBufferSlice) value);
        }
        Bound.send(commandBuffer, changed, pipeline.layout().handle(), device);
        anyDescriptorDirty = false;
        return true;
    }
}
