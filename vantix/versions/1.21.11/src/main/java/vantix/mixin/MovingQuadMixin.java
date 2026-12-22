package vantix.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.compat.Quads;

@Mixin(VertexConsumer.class)
public interface MovingQuadMixin {
    @Inject(method = "putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;[FFFFF[II)V", at = @At("HEAD"))
    private void vantix$seen(PoseStack.Pose pose, BakedQuad quad, float[] bright, float r, float g, float b, float a, int[] light, int overlay, CallbackInfo ci) {
        Object sprite = Quads.movingSprite(quad);
        if (sprite != null) Quads.keepMoving(sprite);
    }
}
