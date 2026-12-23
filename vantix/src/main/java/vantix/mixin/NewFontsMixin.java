package vantix.mixin;

import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.text.Widths;

@Mixin(FontManager.class)
public abstract class NewFontsMixin {
    @Inject(method = {"apply", "updateOptions"}, at = @At("TAIL"))
    private void vantix$new(CallbackInfo ci) { Widths.newFonts(); }
}
