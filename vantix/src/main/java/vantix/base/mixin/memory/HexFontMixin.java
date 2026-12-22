package vantix.base.mixin.memory;

import com.mojang.blaze3d.font.UnbakedGlyph;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.gui.font.CodepointMap;
import net.minecraft.client.gui.font.providers.UnihexProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.pack.HexGlyphs;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.util.TreeMap;

/** Keeps the fallback font packed, see {@link HexGlyphs}. */
@Mixin(UnihexProvider.class)
abstract class HexFontMixin {
    @Shadow @Final @Mutable private CodepointMap<?> glyphs;

    @Unique private HexGlyphs vantix$packed;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$pack(CodepointMap<?> read, CallbackInfo ci) {
        TreeMap<Integer, HexGlyphs.Source[]> blocks = new TreeMap<>();
        Class<?>[] kind = new Class<?>[1];
        read.forEach((character, glyph) -> {
            kind[0] = glyph.getClass();
            blocks.computeIfAbsent(character >> 8, b -> new HexGlyphs.Source[256])[character & 255] = (HexGlyphs.Source) glyph;
        });
        if (kind[0] == null) return;
        HexGlyphs packed = new HexGlyphs(vantix$maker(kind[0]));
        blocks.forEach((high, all) -> packed.add(high << 8, all));
        vantix$packed = packed;
        glyphs = null;
    }

    /** Makes the game's own characters, so they're drawn exactly the same. */
    @Unique
    private static HexGlyphs.Maker vantix$maker(Class<?> glyph) {
        try {
            Constructor<?> constructor = glyph.getDeclaredConstructor(UnihexProvider.LineData.class, int.class, int.class);
            constructor.setAccessible(true);
            MethodHandle make = MethodHandles.lookup().unreflectConstructor(constructor);
            return (rows, left, right) -> {
                try {
                    return (UnbakedGlyph) make.invoke(rows, left, right);
                } catch (Throwable e) {
                    throw new IllegalStateException(e);
                }
            };
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Inject(method = "getGlyph", at = @At("HEAD"), cancellable = true)
    private void vantix$glyph(int character, CallbackInfoReturnable<UnbakedGlyph> cir) {
        if (vantix$packed != null) cir.setReturnValue(vantix$packed.get(character));
    }

    @Inject(method = "getSupportedGlyphs", at = @At("HEAD"), cancellable = true)
    private void vantix$characters(CallbackInfoReturnable<IntSet> cir) {
        if (vantix$packed != null) cir.setReturnValue(vantix$packed.characters());
    }
}
