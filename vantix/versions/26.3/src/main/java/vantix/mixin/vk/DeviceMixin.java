package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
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

/** See {@link KeptPipelines} and {@link Afterwards}. */
@Mixin(VulkanDevice.class)
public abstract class DeviceMixin implements KeptPipelines.Holder {
    @Shadow @Final private VkDevice vkDevice;

    @Unique private final KeptPipelines vantix$pipelines = new KeptPipelines();

    @Override
    public KeptPipelines vantix$pipelines() { return vantix$pipelines; }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$open(CallbackInfo ci, @Local(argsOnly = true) FeatureSet vantix$additions) {
        Rendering.with(vantix$additions.extensions());
        vantix$pipelines.open(vkDevice);
    }

    @WrapMethod(method = "compilePipeline")
    private BackendRenderPipeline.Pending vantix$whileOpen(BackendRenderPipeline.CreateInfo what, Operation<BackendRenderPipeline.Pending> make) {
        return vantix$pipelines.whileOpen(() -> make.call(what));
    }

    @Inject(method = "close", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/vma/Vma;vmaDestroyAllocator(J)V"))
    private void vantix$finish(CallbackInfo ci) {
        Afterwards.finish();
        Rendering.close((VulkanDevice) (Object) this);
    }

    @Inject(method = "close", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkDestroyDevice(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkAllocationCallbacks;)V"))
    private void vantix$close(CallbackInfo ci) { vantix$pipelines.close(); }
}
