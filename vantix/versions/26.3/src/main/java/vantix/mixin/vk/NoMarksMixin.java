package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.backend.vulkan.VulkanBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashSet;
import java.util.Set;

/** On AMD and NVIDIA cards the game leaves a mark at every step, to say in a crash report how far the card got. That costs time in every picture. */
@Mixin(VulkanBackend.class)
public abstract class NoMarksMixin {
    @ModifyExpressionValue(method = "createDevice(Lcom/mojang/renderpearl/api/device/GpuDebugOptions;)Lcom/mojang/renderpearl/api/device/GpuDevice;", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanFeatureSets;optionalFeatureSets()Ljava/util/Set;"))
    private Set<FeatureSet> vantix$none(Set<FeatureSet> extra) {
        if (Boolean.getBoolean("vantix.marks")) return extra;
        Set<FeatureSet> rest = new HashSet<>(extra);
        rest.remove(VulkanFeatureSets.AMD_BUFFER_MARKER_FEATURESET);
        rest.remove(VulkanFeatureSets.NV_DIAGNOSTIC_CHECKPOINT_FEATURESET);
        return rest;
    }
}
