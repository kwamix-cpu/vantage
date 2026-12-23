package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import vantix.text.Laid;

/** See {@link Laid}. */
@Mixin(Font.class)
public abstract class LaidMixin {
    @WrapMethod(method = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;")
    private Font.PreparedText vantix$text(FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int back, Operation<Font.PreparedText> lay) {
        return Laid.lay((Font) (Object) this, text, x, y, color, back, shadow, empty, () -> lay.call(text, x, y, color, shadow, empty, back));
    }

    @WrapMethod(method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;")
    private Font.PreparedText vantix$plain(String text, float x, float y, int color, boolean shadow, int back, Operation<Font.PreparedText> lay) {
        return Laid.lay((Font) (Object) this, text, x, y, color, back, shadow, () -> lay.call(text, x, y, color, shadow, back));
    }
}
