package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.render.DynamicAtlasAllocator;
import net.minecraft.client.gui.render.GuiItemAtlas;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.compat.ItemParts;
import vantix.hud.MovingItems;

/** The pictures of items that move are kept too, and {@link MovingItems} says when one is drawn again. */
@Mixin(GuiItemAtlas.class)
public abstract class MovingItemsMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$new(CallbackInfo ci) { MovingItems.forget(); }

    @ModifyExpressionValue(method = "getOrUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/TrackingItemStackRenderState;isAnimated()Z"))
    private boolean vantix$keep(boolean moves) { return false; }

    @ModifyExpressionValue(method = "getOrUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/DynamicAtlasAllocator$Slot;state()Lnet/minecraft/client/gui/render/DynamicAtlasAllocator$SlotState;"))
    private DynamicAtlasAllocator.SlotState vantix$again(DynamicAtlasAllocator.SlotState state, @Local(argsOnly = true) TrackingItemStackRenderState item, @Local DynamicAtlasAllocator.Slot slot) {
        return state == DynamicAtlasAllocator.SlotState.READY && item.isAnimated() && MovingItems.again(slot.x(), slot.y()) ? DynamicAtlasAllocator.SlotState.STALE : state;
    }

    @WrapOperation(method = "getOrUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiItemAtlas;drawToSlot(IIZLnet/minecraft/client/renderer/item/ItemStackRenderState;)V"))
    private void vantix$draw(GuiItemAtlas atlas, int x, int y, boolean clear, ItemStackRenderState item, Operation<Void> draw) {
        boolean plain = MovingItems.draws(item, x, y);
        if (plain) ItemParts.shines(item, false);
        try {
            draw.call(atlas, x, y, clear, item);
        } finally {
            if (plain) ItemParts.shines(item, true);
        }
    }
}
