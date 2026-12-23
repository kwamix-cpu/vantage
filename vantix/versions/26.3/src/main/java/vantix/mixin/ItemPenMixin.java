package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The sides of an item mostly go to the same place. The game looks that place up again for each side. */
@Mixin(ItemFeatureRenderer.class)
public abstract class ItemPenMixin {
    @Unique private RenderType vantix$type;
    @Unique private VertexConsumer vantix$pen;

    @Inject(method = "prepareMainSubmit", at = {@At("HEAD"), @At("RETURN")})
    private void vantix$fresh(CallbackInfo ci) {
        vantix$type = null;
        vantix$pen = null;
    }

    @WrapOperation(method = "prepareMainSubmit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/ItemFeatureRenderer;getVertexBuilder(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private VertexConsumer vantix$same(ItemFeatureRenderer items, RenderType type, Operation<VertexConsumer> look) {
        if (type == vantix$type) return vantix$pen;
        VertexConsumer pen = look.call(items, type);
        vantix$type = type.canConsolidateConsecutiveGeometry() ? type : null;
        return vantix$pen = pen;
    }
}
