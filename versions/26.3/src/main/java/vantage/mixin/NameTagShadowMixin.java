package vantage.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantage.tweaks.NameTagStyle;

/** Text shadow on nametags (only on the solid pass, not the faint see-through one). 26.3 builds tags in SubmitNodeCollection.nameTag. */
@Mixin(SubmitNodeCollection.class)
public abstract class NameTagShadowMixin {
    @WrapOperation(method = "submitNameTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;nameTag(Lorg/joml/Matrix4f;FFLnet/minecraft/util/FormattedCharSequence;IIILnet/minecraft/client/gui/Font$DisplayMode;)Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Submit;"), require = 0)
    private TextFeatureRenderer.Submit vantage$shadow(Matrix4f pose, float x, float y, FormattedCharSequence text, int light, int color, int bg,
                                                      Font.DisplayMode mode, Operation<TextFeatureRenderer.Submit> original) {
        TextFeatureRenderer.Submit s = original.call(pose, x, y, text, light, color, bg, mode);
        if (mode != Font.DisplayMode.NORMAL || !NameTagStyle.shadow() || !(s.content() instanceof TextFeatureRenderer.Content.Text t) || t.dropShadow()) return s;
        return new TextFeatureRenderer.Submit(s.pose(), s.displayMode(), s.lightCoords(),
                new TextFeatureRenderer.Content.Text(t.x(), t.y(), t.string(), true, t.color(), t.backgroundColor(), t.outlineColor()));
    }
}
