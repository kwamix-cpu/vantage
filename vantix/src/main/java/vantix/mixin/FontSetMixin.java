package vantix.mixin;

import com.mojang.blaze3d.font.GlyphProvider;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.SpecialGlyphs;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.pack.Glyphs;
import vantix.text.Words;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

@Mixin(FontSet.class)
public abstract class FontSetMixin {
    @Shadow @Final private Int2ObjectMap<IntList> glyphsByWidth;

    @Inject(method = "selectProviders", at = @At("HEAD"), cancellable = true)
    private void vantix$select(List<GlyphProvider.Conditional> all, Set<FontOption> options, CallbackInfoReturnable<List<GlyphProvider>> ci) {
        Words.forget();
        List<GlyphProvider> parts = all.stream().filter(p -> p.filter().apply(options)).map(GlyphProvider.Conditional::provider).toList();
        Set<GlyphProvider> used = Collections.newSetFromMap(new IdentityHashMap<>());
        Glyphs.find(parts, (part, c, glyph) -> {
            used.add(part);
            if (glyph.info() != SpecialGlyphs.MISSING) glyphsByWidth.computeIfAbsent(Mth.ceil(glyph.info().getAdvance(false)), w -> new IntArrayList()).add(c);
        });
        ci.setReturnValue(parts.stream().filter(used::contains).toList());
    }
}
