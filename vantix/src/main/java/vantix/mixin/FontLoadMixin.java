package vantix.mixin;

import com.google.common.collect.Lists;
import com.mojang.blaze3d.font.GlyphProvider;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.pack.Glyphs;

import java.util.List;

@Mixin(FontManager.class)
public abstract class FontLoadMixin {
    @Inject(method = "finalizeProviderLoading", at = @At("HEAD"), cancellable = true)
    private void vantix$load(List<GlyphProvider.Conditional> parts, GlyphProvider.Conditional last, CallbackInfo ci) {
        parts.add(0, last);
        // asking for a character is what loads it
        Glyphs.find(Lists.reverse(parts).stream().map(GlyphProvider.Conditional::provider).toList(), null);
        ci.cancel();
    }
}
