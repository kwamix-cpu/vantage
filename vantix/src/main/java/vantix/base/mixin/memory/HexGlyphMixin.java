package vantix.base.mixin.memory;

import net.minecraft.client.gui.font.providers.UnihexProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.pack.HexGlyphs;

/** Lets a character of the fallback font be packed. */
@Mixin(targets = "net.minecraft.client.gui.font.providers.UnihexProvider$Glyph")
abstract class HexGlyphMixin implements HexGlyphs.Source {
    @Shadow @Final private UnihexProvider.LineData contents;
    @Shadow @Final private int left;
    @Shadow @Final private int right;

    @Override
    public UnihexProvider.LineData vantix$rows() {
        return contents;
    }

    @Override
    public int vantix$left() {
        return left;
    }

    @Override
    public int vantix$right() {
        return right;
    }
}
