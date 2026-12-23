package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.ResourceHandle;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Glow;

/** One of the steps that make the lines around glowing things works on their part of the screen only. */
@Mixin(PostPass.class)
public abstract class GlowPassMixin {
    @Unique private boolean vantix$glow;

    @Inject(method = "addToFrame", at = @At("HEAD"))
    private void vantix$which(CallbackInfo ci) { vantix$glow = Glow.adding; }

    @Inject(method = "lambda$addToFrame$1", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;draw(IIII)V"))
    private void vantix$part(CallbackInfo ci, @Local(argsOnly = true) ResourceHandle<RenderTarget> to, @Local RenderPass pass) {
        if (!vantix$glow) return;
        RenderTarget target = to.get();
        int[] part = Glow.part(target.width, target.height);
        if (part != null) pass.enableScissor(part[0], part[1], part[2], part[3]);
    }
}
