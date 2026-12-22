package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.compat.Quads;
import vantix.item.Flat;

import java.util.List;

/** Items are drawn from {@link Flat}. */
@Mixin(ItemRenderer.class)
public abstract class FlatItemsMixin {
    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderQuadList(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Ljava/util/List;[III)V"))
    private static void vantix$draw(PoseStack poses, VertexConsumer to, List<BakedQuad> quads, int[] tints, int light, int overlay, Operation<Void> game,
                                    @Local(argsOnly = true) ItemDisplayContext where, @Local(argsOnly = true) MultiBufferSource buffers, @Local(argsOnly = true) RenderType type) {
        Flat model = Quads.takes(to) ? Flat.of(quads) : null;
        if (model == null) {
            game.call(poses, to, quads, tints, light, overlay);
            return;
        }
        // the hand and the inventory aren't seen from the world's camera
        boolean hide = !where.firstPerson() && !(buffers instanceof OutlineBufferSource) && type.pipeline().isCull();
        model.send(to, model.write(poses.last(), 0, model.size(), tints, light, overlay, hide));
    }
}
