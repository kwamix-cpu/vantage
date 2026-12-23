package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vulkan.VulkanRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashMap;

/** Shaders of resource packs get what the game has for every shader, also where the game didn't hand it over. See {@link PackShaderMixin}. */
@Mixin(VulkanRenderPass.class)
public abstract class GivenMixin {
    @WrapOperation(method = "pushDescriptors", at = @At(value = "INVOKE", target = "Ljava/util/HashMap;get(Ljava/lang/Object;)Ljava/lang/Object;", ordinal = 1))
    private Object vantix$given(HashMap<Object, Object> set, Object name, Operation<Object> get) {
        Object out = get.call(set, name);
        return out != null ? out : vantix$own((String) name);
    }

    @Unique private static Object vantix$own(String name) {
        return switch (name) {
            case "Projection" -> RenderSystem.getProjectionMatrixBuffer();
            case "Fog" -> RenderSystem.getShaderFog();
            case "Lighting" -> RenderSystem.getShaderLights();
            case "Globals" -> RenderSystem.getGlobalSettingsUniform() == null ? null : RenderSystem.getGlobalSettingsUniform().slice();
            default -> null;
        };
    }
}
