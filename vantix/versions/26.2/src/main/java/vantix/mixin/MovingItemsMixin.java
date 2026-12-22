package vantix.mixin;

import net.minecraft.client.gui.render.GuiItemAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.hud.MovingItems;

/** The end of a frame is when the game forgets the pictures of items that move. */
@Mixin(GuiItemAtlas.class)
public abstract class MovingItemsMixin {
    @Inject(method = "endFrame", at = @At("HEAD"), cancellable = true)
    private void vantix$keep(CallbackInfo ci) {
        if (!MovingItems.due()) ci.cancel();
    }
}
