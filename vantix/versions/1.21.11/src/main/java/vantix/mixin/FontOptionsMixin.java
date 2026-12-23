package vantix.mixin;

import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After a change of the font options, underlines and backgrounds went on using a texture that is gone. */
@Mixin(FontManager.class)
public abstract class FontOptionsMixin {
    @Shadow @Final private FontManager.CachedFontProvider anyGlyphs;
    @Shadow @Final private FontManager.CachedFontProvider nonFishyGlyphs;

    @Inject(method = "updateOptions", at = @At("TAIL"))
    private void vantix$again(CallbackInfo ci) {
        anyGlyphs.invalidate();
        nonFishyGlyphs.invalidate();
    }
}
