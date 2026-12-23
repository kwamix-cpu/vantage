package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.text.Stroke;

/** Underlined and struck out text is drawn with one line instead of one for each letter: see {@link Stroke}. */
@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
public abstract class StrokeMixin {
    @Unique private static final String vantix$LETTER = "accept(ILnet/minecraft/network/chat/Style;Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;)Z";
    @Unique private static final String vantix$LINE = "Lnet/minecraft/client/gui/font/glyphs/EffectGlyph;createEffect(FFFFFIIF)Lnet/minecraft/client/gui/font/TextRenderable;";

    @Shadow private List<TextRenderable> effects;

    @Shadow protected abstract void markSize(float left, float top, float right, float bottom);

    @Unique private Stroke vantix$through, vantix$under, vantix$now;
    @Unique private boolean vantix$longer;

    @WrapOperation(method = vantix$LETTER, at = @At(value = "INVOKE", target = vantix$LINE, ordinal = 0))
    private TextRenderable vantix$through(EffectGlyph glyph, float x0, float y0, float x1, float y1, float z, int color, int dark, float shadow, Operation<TextRenderable> make) {
        if (vantix$through == null) vantix$through = new Stroke();
        return vantix$line(vantix$through, glyph, x0, y0, x1, y1, z, color, dark, shadow, make);
    }

    @WrapOperation(method = vantix$LETTER, at = @At(value = "INVOKE", target = vantix$LINE, ordinal = 1))
    private TextRenderable vantix$under(EffectGlyph glyph, float x0, float y0, float x1, float y1, float z, int color, int dark, float shadow, Operation<TextRenderable> make) {
        if (vantix$under == null) vantix$under = new Stroke();
        return vantix$line(vantix$under, glyph, x0, y0, x1, y1, z, color, dark, shadow, make);
    }

    @Unique private TextRenderable vantix$line(Stroke s, EffectGlyph glyph, float x0, float y0, float x1, float y1, float z, int color, int dark, float shadow, Operation<TextRenderable> make) {
        vantix$now = s;
        vantix$longer = s.on(x0, y0, x1, y1, z, color, dark, shadow);
        return make.call(glyph, s.from, y0, x1, y1, z, color, dark, shadow);
    }

    @Inject(method = "addEffect", at = @At("HEAD"), cancellable = true)
    private void vantix$place(TextRenderable line, CallbackInfo ci) {
        Stroke s = vantix$now;
        if (s == null) return;
        vantix$now = null;
        if (vantix$longer && effects != null && s.at < effects.size()) {
            effects.set(s.at, line);
            markSize(line.left(), line.top(), line.right(), line.bottom());
            ci.cancel();
        } else s.at = effects == null ? 0 : effects.size();
    }
}
