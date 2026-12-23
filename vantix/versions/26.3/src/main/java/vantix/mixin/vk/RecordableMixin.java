package vantix.mixin.vk;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.backend.vulkan.VulkanInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.input.Recordable;

import java.util.Set;

/** Vulkan is started with what {@link Recordable} needs. */
@Mixin(VulkanInstance.class)
public abstract class RecordableMixin {
    @Shadow @Final private Set<String> enabledExtensions;

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanDebug;create"))
    private void vantix$recordable(CallbackInfo ci, @Local(ordinal = 0) Set<String> can) {
        String needs = Recordable.needs(can);
        if (needs != null) enabledExtensions.add(needs);
    }
}
