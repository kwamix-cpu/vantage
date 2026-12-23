package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * With improved transparency everything see-through is drawn by shaders that need no order. Things of other mods often have
 * no such shader, and the game stops with an error at them. They're drawn with the solid things instead.
 */
@Mixin(SubmitNodeCollection.class)
public abstract class NoOrderMixin {
    @Shadow @Final public SimpleFeatureRenderPhase solid;
    @Shadow @Final public SimpleFeatureRenderPhase oitTranslucent;

    @Unique private static boolean vantix$without(RenderType type) { return type.state.oitPipelineSet == null; }

    @ModifyExpressionValue(method = {"submitCustomGeometry", "submitShapeOutline"}, at = {
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;translucentCustomGeometry:Lnet/minecraft/client/renderer/feature/phase/SimpleFeatureRenderPhase;"),
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;shapeOutlines:Lnet/minecraft/client/renderer/feature/phase/SimpleFeatureRenderPhase;"),
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;afterTerrain:Lnet/minecraft/client/renderer/feature/phase/SimpleFeatureRenderPhase;")})
    private SimpleFeatureRenderPhase vantix$place(SimpleFeatureRenderPhase place, @Local(argsOnly = true) RenderType type) {
        return place == oitTranslucent && vantix$without(type) ? solid : place;
    }

    @ModifyExpressionValue(method = {"submitModel", "submitBlockModel"}, at = {
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;translucentModels:Lnet/minecraft/client/renderer/feature/phase/FeatureRenderPhase;"),
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;translucentBlocksAndItems:Lnet/minecraft/client/renderer/feature/phase/FeatureRenderPhase;")})
    private FeatureRenderPhase<?> vantix$place(FeatureRenderPhase<?> place, @Local(argsOnly = true) RenderType type) {
        return place == oitTranslucent && vantix$without(type) ? solid : place;
    }

    @ModifyExpressionValue(method = "submitItem", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;translucentBlocksAndItems:Lnet/minecraft/client/renderer/feature/phase/FeatureRenderPhase;"))
    private FeatureRenderPhase<?> vantix$place(FeatureRenderPhase<?> place, @Local(argsOnly = true) ItemQuads quads, @Local(argsOnly = true) ItemStackRenderState.FoilType shine) {
        if (place == oitTranslucent) for (BakedQuad quad : quads.translucent()) {
            BakedQuad.MaterialInfo look = quad.materialInfo();
            if (vantix$without(switch (shine) {
                case NONE -> look.itemRenderType();
                case STANDARD -> look.itemGlintRenderType();
                case SPECIAL -> look.itemGlintSpecialRenderType();
            })) return solid;
        }
        return place;
    }
}
