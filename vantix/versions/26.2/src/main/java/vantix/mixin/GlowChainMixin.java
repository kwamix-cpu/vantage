package vantix.mixin;

import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vantix.draw.Glow;

/** The lines around glowing things are flat: the picture they're made in needs no depth to be cleared each frame. */
@Mixin(PostChain.class)
public abstract class GlowChainMixin {
    @ModifyArg(method = "addToFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/resource/RenderTargetDescriptor;<init>(IIZLorg/joml/Vector4fc;Lcom/mojang/blaze3d/GpuFormat;)V"), index = 2)
    private boolean vantix$flat(boolean depth) { return depth && !Glow.adding; }
}
