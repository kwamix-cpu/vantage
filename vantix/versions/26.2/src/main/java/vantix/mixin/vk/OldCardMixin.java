package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vulkan.VulkanBackend;
import com.mojang.blaze3d.vulkan.VulkanPhysicalDevice;
import com.mojang.blaze3d.vulkan.init.VulkanFeature;
import com.mojang.blaze3d.vulkan.init.VulkanPNextStruct;
import com.mojang.blaze3d.systems.BackendCreationException;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDevicePortabilitySubsetFeaturesKHR;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vk.Rendering;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** What {@link Rendering} can do without is asked for, and no longer demanded. */
@Mixin(VulkanBackend.class)
public abstract class OldCardMixin {
    @Shadow @Final @Mutable public static Set<String> REQUIRED_DEVICE_EXTENSIONS;
    @Shadow @Final @Mutable public static Set<VulkanFeature> REQUIRED_DEVICE_FEATURES;
    @Shadow @Final public static VulkanPNextStruct DYNAMIC_RENDERING_FEATURES_STRUCT;
    @Shadow @Final public static VulkanPNextStruct SYNC2_FEATURES_STRUCT;

    /** The additions that may be missing, and what has to be turned on for them if anything. */
    @Unique private static final Map<String, VulkanFeature> vantix$extra = new HashMap<>();
    /** On a Mac Vulkan runs on top of the system's own Metal, and the game draws with triangle fans that not every one of those can. */
    @Unique private static final VulkanFeature vantix$fans = new VulkanFeature(new VulkanPNextStruct(1000163000, VkPhysicalDevicePortabilitySubsetFeaturesKHR.SIZEOF), "triangleFans", VkPhysicalDevicePortabilitySubsetFeaturesKHR.TRIANGLEFANS);
    @Unique private static final String vantix$MAC = "VK_KHR_portability_subset";

    @Shadow private static boolean isFeatureSupported(VkPhysicalDevice card, VulkanFeature feature) { throw new AssertionError(); }

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void vantix$less(CallbackInfo ci) {
        vantix$extra.put(Rendering.PUSH, null);
        Set<VulkanFeature> features = new HashSet<>(REQUIRED_DEVICE_FEATURES);
        for (VulkanFeature feature : REQUIRED_DEVICE_FEATURES) {
            if (feature.struct() == DYNAMIC_RENDERING_FEATURES_STRUCT) vantix$extra.put(Rendering.LOOSE, feature);
            else if (feature.struct() == SYNC2_FEATURES_STRUCT) vantix$extra.put(Rendering.SYNC, feature);
            else continue;
            features.remove(feature);
        }
        REQUIRED_DEVICE_FEATURES = Set.copyOf(features);
        Set<String> additions = new HashSet<>(REQUIRED_DEVICE_EXTENSIONS);
        additions.removeAll(vantix$extra.keySet());
        REQUIRED_DEVICE_EXTENSIONS = Set.copyOf(additions);
    }

    @WrapOperation(method = "createDevice(JLcom/mojang/blaze3d/shaders/ShaderSource;Lcom/mojang/blaze3d/shaders/GpuDebugOptions;Ljava/lang/Runnable;)Lcom/mojang/blaze3d/systems/GpuDevice;", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vulkan/VulkanBackend;createDevice(Ljava/util/Collection;Lcom/mojang/blaze3d/vulkan/VulkanPhysicalDevice;Ljava/util/Set;)Lorg/lwjgl/vulkan/VkDevice;"))
    private VkDevice vantix$ifThere(Collection<String> additions, VulkanPhysicalDevice card, Set<VulkanFeature> features, Operation<VkDevice> create, @Local(ordinal = 0) Set<String> known) {
        // another mod can hand over a copy, and what's only added to that is never used
        if (!Rendering.OLD) vantix$extra.forEach((name, feature) -> {
            if (!card.hasDeviceExtension(name) || feature != null && !isFeatureSupported(card.vkPhysicalDevice(), feature)) return;
            additions.add(name);
            known.add(name);
            if (feature != null) features.add(feature);
        });
        if (additions.contains(vantix$MAC)) features.add(vantix$fans);
        return create.call(additions, card, features);
    }

    @ModifyReturnValue(method = "isDeviceSuitable", at = @At("RETURN"))
    private static boolean vantix$withFans(boolean suitable, VkPhysicalDevice card) throws BackendCreationException {
        if (!suitable) return false;
        try (VulkanPhysicalDevice about = new VulkanPhysicalDevice(card)) {
            return !about.hasDeviceExtension(vantix$MAC) || isFeatureSupported(card, vantix$fans);
        }
    }
}
