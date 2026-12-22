package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.hud.MovingItems;

@Mixin(GuiRenderer.class)
public abstract class MovingItemsMixin {
    @Unique private boolean vantix$due;

    @Inject(method = "prepareItemElements", at = @At("HEAD"))
    private void vantix$ask(CallbackInfo ci) { vantix$due = MovingItems.due(); }

    /** The first time it asks is whether the item's picture is drawn anew. */
    @ModifyExpressionValue(method = "method_71055", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/renderer/item/TrackingItemStackRenderState;isAnimated()Z"))
    private boolean vantix$moves(boolean moves) { return moves && vantix$due; }
}
