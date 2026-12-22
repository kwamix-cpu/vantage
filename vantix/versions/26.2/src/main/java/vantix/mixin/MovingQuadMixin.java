package vantix.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.compat.Quads;

@Mixin(VertexConsumer.class)
public interface MovingQuadMixin {
    @Inject(method = "putBakedQuad", at = @At("HEAD"))
    private void vantix$seen(PoseStack.Pose pose, BakedQuad quad, QuadInstance with, CallbackInfo ci) {
        Object sprite = Quads.movingSprite(quad);
        if (sprite != null) Quads.keepMoving(sprite);
    }

    @Inject(method = "putBlockBakedQuad", at = @At("HEAD"))
    private void vantix$seen(float x, float y, float z, BakedQuad quad, QuadInstance with, CallbackInfo ci) {
        Object sprite = Quads.movingSprite(quad);
        if (sprite != null) Quads.keepMoving(sprite);
    }
}
