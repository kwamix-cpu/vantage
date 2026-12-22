package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.text.Words;

@Mixin(NameTagFeatureRenderer.class)
public abstract class NameTextMixin {
    @WrapOperation(method = "prepareText", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/Component;getVisualOrderText()Lnet/minecraft/util/FormattedCharSequence;"))
    private static FormattedCharSequence vantix$order(Component name, Operation<FormattedCharSequence> make) { return Words.order(name); }

    @WrapOperation(method = "prepareText", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"))
    private static Font.PreparedText vantix$lay(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int back, Operation<Font.PreparedText> make) {
        return Words.lay(text, x, y, color, back, shadow, empty, false, () -> make.call(font, text, x, y, color, shadow, empty, back));
    }
}
