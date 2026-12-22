package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.model.Models;

/** Tells {@link Models} what each model is drawn with. */
@Mixin(ModelFeatureRenderer.class)
public abstract class ModelTypeMixin {
    @WrapOperation(method = "prepareModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void vantix$type(Model<?> model, PoseStack poses, VertexConsumer to, int light, int overlay, int color, Operation<Void> game,
                             @Local(argsOnly = true) ModelFeatureRenderer.Submit<?> submit) {
        Models.with(submit.sheetedDecalPose() == null && submit.uvMapping() == null ? submit.renderType() : null);
        game.call(model, poses, to, light, overlay, color);
        Models.with(null);
    }
}
