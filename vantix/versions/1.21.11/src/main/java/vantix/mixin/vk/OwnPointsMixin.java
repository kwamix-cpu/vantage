package vantix.mixin.vk;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vulkan only takes numbers that start at a multiple of their size. The width of a line comes after three single bytes. */
@Mixin(VertexFormat.Builder.class)
public abstract class OwnPointsMixin {
    @Shadow private int offset;

    @Inject(method = "add", at = @At("HEAD"))
    private void vantix$even(String name, VertexFormatElement what, CallbackInfoReturnable<VertexFormat.Builder> cir) {
        if (what == VertexFormatElement.LINE_WIDTH) offset = offset + 3 & ~3;
    }
}
