package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.GlyphBitmap;
import net.minecraft.client.gui.font.FontTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.text.Space;

/** See {@link Space}. */
@Mixin(FontTexture.Node.class)
public abstract class SpaceMixin implements Space {
    @Shadow private FontTexture.Node left;
    @Shadow private FontTexture.Node right;
    @Shadow private boolean occupied;

    @Unique private Left vantix$left;

    @Override public int vantix$wide() { return vantix$left.wide; }
    @Override public int vantix$high() { return vantix$left.high; }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$new(int x, int y, int width, int height, CallbackInfo ci) { vantix$left = new Left(width, height); }

    @WrapMethod(method = "insert")
    private FontTexture.Node vantix$look(GlyphBitmap glyph, Operation<FontTexture.Node> insert) {
        int w = glyph.getPixelWidth(), h = glyph.getPixelHeight();
        if (!vantix$left.fits(w, h)) return null;
        FontTexture.Node place = insert.call(glyph);
        if (place == null) vantix$left.failed(w, h);
        if (left != null && right != null) vantix$left.halves((Space) left, (Space) right);
        else if (occupied) vantix$left.wide = vantix$left.high = -1;
        return place;
    }
}
