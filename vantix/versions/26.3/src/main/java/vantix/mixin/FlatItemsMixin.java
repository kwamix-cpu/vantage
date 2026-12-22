package vantix.mixin;

import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.item.Flat;

/** Items are drawn from {@link Flat}. The game keeps those with a shine of their own, such as compasses, and those with an outline. */
@Mixin(ItemFeatureRenderer.class)
public abstract class FlatItemsMixin extends RenderTypeFeatureRenderer<ItemFeatureRenderer.Submit> {
    /** The hand and the inventory aren't seen from the world's camera. */
    @Unique private static boolean vantix$hides(ItemFeatureRenderer.Submit submit, RenderType type) {
        return !submit.displayContext().firstPerson() && type.pipeline().isCull();
    }

    @Inject(method = "prepareMainSubmit", at = @At("HEAD"), cancellable = true)
    private void vantix$main(ItemFeatureRenderer.Submit submit, CallbackInfo ci) {
        if (submit.foilType() == ItemStackRenderState.FoilType.SPECIAL) return;
        Flat model = Flat.of(submit.quads());
        if (model == null) return;
        for (int from = 0, to; from < model.size(); from = to) {
            to = model.sameUntil(from);
            BakedQuad.MaterialInfo look = (BakedQuad.MaterialInfo) model.types[from];
            RenderType type = submit.foilType() == ItemStackRenderState.FoilType.STANDARD ? look.itemGlintRenderType() : look.itemRenderType();
            int n = model.write(submit.pose(), from, to, submit.tintLayers(), submit.lightCoords(), submit.overlayCoords(), vantix$hides(submit, type));
            if (n > 0) model.send(this.getVertexBuilder(type), n);
        }
        ci.cancel();
    }
}
