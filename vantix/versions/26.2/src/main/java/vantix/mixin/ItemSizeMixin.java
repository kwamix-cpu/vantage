package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.ItemSize;

/** Items on the ground: see {@link ItemSize}. */
@Mixin(ItemStackRenderState.class)
public abstract class ItemSizeMixin {
    @Shadow ItemDisplayContext displayContext;
    @Shadow private int activeLayerCount;
    @Shadow private AABB cachedModelBoundingBox;
    @Shadow private ItemStackRenderState.LayerRenderState[] layers;

    @WrapMethod(method = "getModelBoundingBox")
    private AABB vantix$known(Operation<AABB> measure) {
        if (cachedModelBoundingBox != null || activeLayerCount != 1) return measure.call();
        ItemStackRenderState.LayerRenderState layer = layers[0];
        return cachedModelBoundingBox = ItemSize.of(layer, layer.extents, layer.itemTransform, layer.localTransform, displayContext.leftHand(), () -> measure.call());
    }
}
