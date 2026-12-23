package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.font.GlyphInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Scrambled text changes its letters all the time. They can be a little wider or narrower, so the text after them shook. They keep the width of the real letter here. */
@Mixin(Font.class)
public abstract class SteadyScrambleMixin {
    @ModifyExpressionValue(method = "getGlyph", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GlyphSource;getRandomGlyph(Lnet/minecraft/util/RandomSource;I)Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;"))
    private BakedGlyph vantix$steady(BakedGlyph shown, @Local(ordinal = 0) BakedGlyph real) { return new vantix$Disguise(shown, real.info()); }

    @Unique private record vantix$Disguise(BakedGlyph shown, GlyphInfo info) implements BakedGlyph {
        @Override
        public TextRenderable.Styled createGlyph(float x, float y, int color, int dark, Style style, float bold, float shadow) {
            return shown.createGlyph(x, y, color, dark, style, bold, shadow);
        }
    }
}
