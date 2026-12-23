package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.item.BlockModelWrapper;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Soft;

import java.util.List;
import java.util.function.Function;

/** Every flat item is drawn as if it was see-through. The ones that aren't are now drawn as solid, so they needn't be sorted. */
@Mixin(BlockModelWrapper.class)
public abstract class SolidItemMixin {
    @Shadow @Final private List<BakedQuad> quads;
    @Unique private static final RenderType vantix$solid = RenderTypes.entityCutout(TextureAtlas.LOCATION_ITEMS);
    @Unique private Boolean vantix$soft;

    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Ljava/util/function/Function;apply(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object vantix$type(Object type, @Local ItemStackRenderState.LayerRenderState layer) {
        if (type != Sheets.translucentItemSheet()) return type;
        for (int tint : layer.tintLayers) if (tint >>> 24 != 255) return type;
        if (vantix$soft == null) vantix$soft = quads.isEmpty() || quads.stream().anyMatch(q -> Soft.is(q.sprite()));
        return vantix$soft ? type : vantix$solid;
    }
}
