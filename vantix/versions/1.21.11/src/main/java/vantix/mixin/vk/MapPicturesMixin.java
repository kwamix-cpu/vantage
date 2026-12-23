package vantix.mixin.vk;

import com.mojang.blaze3d.textures.GpuTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vulkan.Gpu;

/** The parts of Xaero's maps are drawn together, each with its own picture. */
@Pseudo
@Mixin(targets = {"xaero.common.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider", "xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider"}, remap = false)
public abstract class MapPicturesMixin {
    @Inject(method = "defaultTextureBind", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vantix$swap(GpuTexture picture, CallbackInfo ci) {
        Gpu gpu = Gpu.now();
        if (gpu == null) return;
        if (picture != null) gpu.swap(picture);
        ci.cancel();
    }
}
