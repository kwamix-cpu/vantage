package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vulkan.VulkanCommandEncoder;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import com.mojang.blaze3d.vulkan.VulkanQueue;
import com.mojang.blaze3d.vulkan.VulkanUtils;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.vk.Starts;

/** See {@link Starts}. 26.3 has the same of its own. */
@Mixin(VulkanCommandEncoder.class)
public abstract class StartsMixin implements Starts {
    @Shadow @Final private VulkanDevice device;
    @Shadow private VulkanQueue.Submission submissionBuilder;

    @Shadow public abstract VkCommandBuffer allocateAndBeginTransientCommandBuffer();

    @Unique private VkCommandBuffer vantix$starts;

    @Override
    public VkCommandBuffer vantix$starts() {
        if (vantix$starts == null) vantix$starts = allocateAndBeginTransientCommandBuffer();
        return vantix$starts;
    }

    @Inject(method = "textureInitCommandBuffer", at = @At("HEAD"), cancellable = true)
    private void vantix$texture(CallbackInfoReturnable<VkCommandBuffer> cir) { cir.setReturnValue(vantix$starts()); }

    /** They're put in line when they're complete, and not when they begin, so that the starts can go first. */
    @WrapWithCondition(method = "commandBuffer", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vulkan/VulkanQueue$Submission;executeCommands(Lorg/lwjgl/vulkan/VkCommandBuffer;)V"))
    private boolean vantix$notYet(VulkanQueue.Submission line, VkCommandBuffer commands) { return false; }

    @Inject(method = "endCommandBuffer", at = @At("HEAD"))
    private void vantix$first(CallbackInfo ci) {
        VkCommandBuffer starts = vantix$starts;
        if (starts == null) return;
        vantix$starts = null;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VulkanCommandEncoder.memoryBarrier(starts, stack);
        }
        VulkanUtils.crashIfFailure(device, VK12.vkEndCommandBuffer(starts), "Failed to end VkCommandBuffer");
        submissionBuilder.executeCommands(starts);
    }

    @WrapOperation(method = "endCommandBuffer", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkEndCommandBuffer(Lorg/lwjgl/vulkan/VkCommandBuffer;)I"))
    private int vantix$then(VkCommandBuffer commands, Operation<Integer> end) {
        int result = end.call(commands);
        submissionBuilder.executeCommands(commands);
        return result;
    }
}
