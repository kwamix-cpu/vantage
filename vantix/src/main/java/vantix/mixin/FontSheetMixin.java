package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.font.FontTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Letters are kept on bigger textures: a text with many kinds of letters is one draw then, not one for each texture. */
@Mixin(FontTexture.class)
public abstract class FontSheetMixin {
    @Unique private static final int SIDE = 1024;

    @ModifyExpressionValue(method = "<init>", at = @At(value = "CONSTANT", args = "intValue=256"))
    private int vantix$size(int side) { return SIDE; }

    @ModifyExpressionValue(method = "add", at = @At(value = "CONSTANT", args = "floatValue=256"))
    private float vantix$place(float side) { return SIDE; }
}
