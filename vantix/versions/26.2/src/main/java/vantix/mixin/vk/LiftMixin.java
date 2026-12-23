package vantix.mixin.vk;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vulkan.VulkanRenderPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Things drawn on top of a block are lifted off it a little so they don't flicker. The game forgot those that only do it by the slope. */
@Mixin(VulkanRenderPipeline.class)
public abstract class LiftMixin {
    @ModifyArg(method = "compile", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkPipelineRasterizationStateCreateInfo;depthBiasEnable(Z)Lorg/lwjgl/vulkan/VkPipelineRasterizationStateCreateInfo;"))
    private static boolean vantix$either(boolean on, @Local(argsOnly = true) RenderPipeline what) {
        return what.getDepthStencilState().depthBiasConstant() != 0.0F || what.getDepthStencilState().depthBiasScaleFactor() != 0.0F;
    }
}
