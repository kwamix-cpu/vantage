package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.text.Brush;
import vantix.text.Words;

/** Text in the world is laid out by {@link Words}. */
@Mixin(Font.class)
public abstract class TextDrawMixin {
    @WrapOperation(method = "drawInBatch(Lnet/minecraft/network/chat/Component;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/Component;getVisualOrderText()Lnet/minecraft/util/FormattedCharSequence;"))
    private FormattedCharSequence vantix$order(Component name, Operation<FormattedCharSequence> make) { return Words.order(name); }

    @WrapOperation(method = {"drawInBatch*", "drawInBatch8xOutline"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"))
    private Font.PreparedText vantix$lay(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int back, Operation<Font.PreparedText> make) {
        return Words.lay(text, x, y, color, back, shadow, empty, false, () -> make.call(font, text, x, y, color, shadow, empty, back));
    }

    @WrapOperation(method = {"drawInBatch*", "drawInBatch8xOutline"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font$GlyphVisitor;forMultiBufferSource(Lnet/minecraft/client/renderer/MultiBufferSource;Lorg/joml/Matrix4f;Lnet/minecraft/client/gui/Font$DisplayMode;I)Lnet/minecraft/client/gui/Font$GlyphVisitor;"))
    private Font.GlyphVisitor vantix$brush(MultiBufferSource to, Matrix4f pose, Font.DisplayMode mode, int light, Operation<Font.GlyphVisitor> make) {
        return new Brush(to, pose, mode, light);
    }
}
