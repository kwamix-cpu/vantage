package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.Glow;
import vantix.draw.GlowDraw;

/** Notes what is drawn as glowing. */
@Mixin(StagedVertexBuffer.class)
public abstract class GlowStagedMixin {
    @Inject(method = "appendDraw(Lcom/mojang/renderpearl/api/vertex/VertexFormat;Lcom/mojang/renderpearl/api/pipeline/PrimitiveTopology;Lcom/mojang/blaze3d/vertex/VertexSorting;)Lnet/minecraft/client/renderer/StagedVertexBuffer$Draw;", at = @At("RETURN"))
    private void vantix$from(CallbackInfoReturnable<StagedVertexBuffer.Draw> cir, @Local(argsOnly = true) VertexFormat format) {
        if (format == DefaultVertexFormat.POSITION_TEX_COLOR) ((GlowDraw) cir.getReturnValue()).vantix$from();
    }

    @Inject(method = "getExecuteInfo", at = @At("HEAD"))
    private void vantix$glows(StagedVertexBuffer.Draw draw, CallbackInfoReturnable<StagedVertexBuffer.ExecuteInfo> cir) {
        if (Glow.drawing && !draw.isEmpty()) ((GlowDraw) draw).vantix$glows();
    }
}
