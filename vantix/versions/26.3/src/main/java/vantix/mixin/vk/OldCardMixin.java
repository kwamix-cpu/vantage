package vantix.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import com.mojang.renderpearl.backend.vulkan.init.VulkanFeature;
import com.mojang.renderpearl.backend.vulkan.init.VulkanPNextStruct;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.vk.Rendering;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What {@link Rendering} can do without is asked for, and no longer demanded. */
@Mixin(VulkanFeatureSets.class)
public abstract class OldCardMixin {
    @Shadow @Final @Mutable public static FeatureSet REQUIRED_FEATURESET;
    @Shadow @Final public static VulkanPNextStruct DYNAMIC_RENDERING_FEATURES_STRUCT;
    @Shadow @Final public static VulkanPNextStruct SYNC2_FEATURES_STRUCT;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void vantix$less(CallbackInfo ci) {
        FeatureSet all = REQUIRED_FEATURESET;
        Set<String> additions = new HashSet<>(all.extensions());
        List.of(Rendering.LOOSE, Rendering.PUSH, Rendering.SYNC).forEach(additions::remove);
        Set<VulkanFeature> features = new HashSet<>(all.features());
        features.removeIf(feature -> feature.struct() == DYNAMIC_RENDERING_FEATURES_STRUCT || feature.struct() == SYNC2_FEATURES_STRUCT);
        REQUIRED_FEATURESET = new FeatureSet(all.name(), additions, features, all.condition());
    }

    @Inject(method = "optionalFeatureSets", at = @At("RETURN"))
    private static void vantix$ifThere(CallbackInfoReturnable<Set<FeatureSet>> cir) {
        if (Rendering.OLD) return;
        Set<FeatureSet> extra = cir.getReturnValue();
        extra.add(new FeatureSet("Dynamic rendering", Set.of(Rendering.LOOSE), Set.of(new VulkanFeature(DYNAMIC_RENDERING_FEATURES_STRUCT, "dynamicRendering"))));
        extra.add(new FeatureSet("Push descriptors", Set.of(Rendering.PUSH), Set.of()));
        extra.add(new FeatureSet("Synchronization 2", Set.of(Rendering.SYNC), Set.of(new VulkanFeature(SYNC2_FEATURES_STRUCT, "synchronization2"))));
    }
}
