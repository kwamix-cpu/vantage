package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vulkan.VulkanCommandEncoder;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import com.mojang.blaze3d.vulkan.VulkanRenderPipeline;
import org.lwjgl.vulkan.VkDevice;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vk.Afterwards;
import vantix.vk.KeptPipelines;
import vantix.vk.Rendering;

import java.util.Collection;
import java.util.Set;
import java.util.function.Consumer;

/** See {@link KeptPipelines} and {@link Afterwards}. */
@Mixin(VulkanDevice.class)
public abstract class DeviceMixin implements KeptPipelines.Holder {
    @Shadow @Final private VkDevice vkDevice;
    @Shadow @Final private VulkanCommandEncoder commandEncoder;

    @Shadow public abstract void clearPipelineCache();

    @Unique private final KeptPipelines vantix$pipelines = new KeptPipelines();

    @Override
    public KeptPipelines vantix$pipelines() { return vantix$pipelines; }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$open(CallbackInfo ci, @Local(argsOnly = true) Set<String> vantix$additions) {
        Rendering.with(vantix$additions);
        vantix$pipelines.open(vkDevice);
    }

    @Inject(method = "close", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/vma/Vma;vmaDestroyAllocator(J)V"))
    private void vantix$finish(CallbackInfo ci) {
        Afterwards.finish();
        Rendering.close((VulkanDevice) (Object) this);
    }

    @Inject(method = "close", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkDestroyDevice(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkAllocationCallbacks;)V"))
    private void vantix$close(CallbackInfo ci) { vantix$pipelines.close(); }

    /** On a reload the card may still be drawing with the old ones, so they go once it's done. */
    @WrapOperation(method = "clearPipelineCache", at = @At(value = "INVOKE", target = "Ljava/util/Collection;forEach(Ljava/util/function/Consumer;)V", ordinal = 0))
    private void vantix$later(Collection<VulkanRenderPipeline> all, Consumer<VulkanRenderPipeline> destroy, Operation<Void> each) { each.call(all, (Consumer<VulkanRenderPipeline>) commandEncoder::queueForDestroy); }

    @Inject(method = "close", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vulkan/VulkanCommandEncoder;destroy()V"))
    private void vantix$atOnce(CallbackInfo ci) { clearPipelineCache(); }
}
