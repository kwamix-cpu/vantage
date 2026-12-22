package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.MapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.map.MapSheets;

/** Maps in menus, such as the cartography table's. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class MapMenuMixin {
    @WrapOperation(method = "map", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;innerBlit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuSampler;IIIIFFFFI)V"))
    private void vantix$draw(GuiGraphicsExtractor to, RenderPipeline how, GpuTextureView texture, GpuSampler sampler, int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1, int color,
            Operation<Void> draw, @Local(argsOnly = true) MapRenderState state) {
        MapSheets.Place p = ((MapSheets.Spot) state).vantix$place();
        if (p == null || state.texture != p.sheet) draw.call(to, how, texture, sampler, x0, y0, x1, y1, u0, u1, v0, v1, color);
        else draw.call(to, how, texture, sampler, x0, y0, x1, y1, p.u0, p.u1, p.v0, p.v1, color);
    }
}
