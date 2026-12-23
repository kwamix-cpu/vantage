package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.resources.language.FormattedBidiReorder;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.SubStringSource;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.text.Straight;

/** See {@link Straight}. */
@Mixin(FormattedBidiReorder.class)
public abstract class StraightTextMixin {
    @Inject(method = "reorder", at = @At("HEAD"), cancellable = true)
    private static void vantix$asItIs(FormattedText text, boolean rightToLeft, CallbackInfoReturnable<FormattedCharSequence> cir) {
        FormattedCharSequence line = rightToLeft ? null : Straight.of(text);
        if (line != null) cir.setReturnValue(line);
    }

    /** The same for a line with colour codes, once the game has turned them into colours. */
    @Inject(method = "reorder", at = @At(value = "NEW", target = "com/ibm/icu/text/Bidi"), cancellable = true)
    private static void vantix$coloured(FormattedText text, boolean rightToLeft, CallbackInfoReturnable<FormattedCharSequence> cir, @Local SubStringSource line) {
        String all = line.getPlainText();
        if (!rightToLeft && Straight.only(all, true)) cir.setReturnValue(FormattedCharSequence.composite(line.substring(0, all.length(), false)));
    }
}
