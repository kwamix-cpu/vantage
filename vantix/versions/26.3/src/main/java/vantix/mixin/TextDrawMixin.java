package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.text.Words;

/** Text in the world is laid out by {@link Words}. */
@Mixin(TextFeatureRenderer.class)
public abstract class TextDrawMixin {
    @WrapOperation(method = "renderText", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"))
    private static Font.PreparedText vantix$lay(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int back, Operation<Font.PreparedText> make) {
        return Words.lay(text, x, y, color, back, shadow, empty, false, () -> make.call(font, text, x, y, color, shadow, empty, back));
    }

    @WrapOperation(method = "renderText", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;prepare8xTextOutline(Lnet/minecraft/util/FormattedCharSequence;FFI)Lnet/minecraft/client/gui/Font$PreparedText;"))
    private static Font.PreparedText vantix$outline(Font font, FormattedCharSequence text, float x, float y, int color, Operation<Font.PreparedText> make) {
        return Words.lay(text, x, y, color, 0, false, false, true, () -> make.call(font, text, x, y, color));
    }
}
