package vantix.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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
            RenderType type = (RenderType) model.types[from];
            int n = model.write(submit.pose(), from, to, submit.tintLayers(), submit.lightCoords(), submit.overlayCoords(), vantix$hides(submit, type));
            if (n > 0) model.send(this.getVertexBuilder(type), n);
        }
        ci.cancel();
    }

    @Shadow protected abstract VertexConsumer getFoilBuffer(RenderType renderType, PoseStack.@Nullable Pose foilDecalPose);

    @Inject(method = "prepareFoilSubmit", at = @At("HEAD"), cancellable = true)
    private void vantix$foil(ItemFeatureRenderer.Submit submit, CallbackInfo ci) {
        if (submit.foilType() != ItemStackRenderState.FoilType.STANDARD || submit.outlineColor() != 0) return;
        Flat model = Flat.of(submit.quads());
        if (model == null) return;
        for (int from = 0, to; from < model.size(); from = to) {
            to = model.sameUntil(from);
            RenderType type = (RenderType) model.types[from];
            // the same corners as the item itself, so the shine lies exactly on it
            int n = model.write(submit.pose(), from, to, submit.tintLayers(), submit.lightCoords(), submit.overlayCoords(), vantix$hides(submit, type));
            if (n > 0) model.send(this.getFoilBuffer(type, null), n);
        }
        ci.cancel();
    }
}
