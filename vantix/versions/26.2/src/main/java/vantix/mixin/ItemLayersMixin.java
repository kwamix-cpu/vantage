package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every mob gets room for the items in both hands and on its head, though most hold nothing. The room is made with the item. */
@Mixin(ItemStackRenderState.class)
public abstract class ItemLayersMixin {
    @Shadow ItemStackRenderState.LayerRenderState[] layers;

    /** Stands for the room that isn't made yet. Nothing is ever written to it. */
    @Unique private static ItemStackRenderState.LayerRenderState vantix$none;

    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "(Lnet/minecraft/client/renderer/item/ItemStackRenderState;)Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;"))
    private ItemStackRenderState.LayerRenderState vantix$later(ItemStackRenderState item, Operation<ItemStackRenderState.LayerRenderState> make) {
        if (vantix$none == null) vantix$none = make.call(item);
        return vantix$none;
    }

    @Inject(method = "ensureCapacity", at = @At("HEAD"))
    private void vantix$now(int more, CallbackInfo ci) {
        if (layers[0] == vantix$none) layers[0] = ((ItemStackRenderState) (Object) this).new LayerRenderState();
    }
}
