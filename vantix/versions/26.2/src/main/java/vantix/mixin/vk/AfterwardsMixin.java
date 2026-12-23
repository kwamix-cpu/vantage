package vantix.mixin.vk;

import com.mojang.blaze3d.vulkan.Destroyable;
import com.mojang.blaze3d.vulkan.DestructionQueue;
import com.mojang.blaze3d.vulkan.VulkanCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vantix.vk.Afterwards;

/** See {@link Afterwards}. */
@Mixin(VulkanCommandEncoder.class)
public abstract class AfterwardsMixin {
    @SuppressWarnings("unchecked")
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vulkan/DestructionQueue;<init>(ILcom/mojang/blaze3d/vulkan/DestructionQueue$Destroyer;)V"))
    private DestructionQueue.Destroyer<?> vantix$beside(DestructionQueue.Destroyer<?> own) { return new Afterwards((DestructionQueue.Destroyer<Destroyable>) own); }
}
