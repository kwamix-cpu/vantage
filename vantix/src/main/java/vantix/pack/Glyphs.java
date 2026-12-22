package vantix.pack;

import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.UnbakedGlyph;
import it.unimi.dsi.fastutil.ints.IntIterator;
import org.jspecify.annotations.Nullable;

import java.util.BitSet;
import java.util.List;

/**
 * Finds which of a font's parts draws each character. The game asks every part for every character; here each part is only
 * asked for those it says it has and that no part before it draws.
 */
public final class Glyphs {
    private Glyphs() {}

    public interface Found {
        void accept(GlyphProvider part, int character, UnbakedGlyph glyph);
    }

    /** Goes through the parts, the first one that has a character being the one that draws it. */
    public static void find(List<GlyphProvider> parts, @Nullable Found found) {
        BitSet done = new BitSet(), missed = new BitSet();
        for (GlyphProvider part : parts) {
            IntIterator characters = part.getSupportedGlyphs().iterator();
            while (characters.hasNext()) {
                int c = characters.nextInt();
                if (done.get(c)) continue;
                UnbakedGlyph glyph = part.getGlyph(c);
                if (glyph == null) {
                    missed.set(c);
                    continue;
                }
                done.set(c);
                if (found != null) found.accept(part, c, glyph);
            }
        }
        // what a part says it has but doesn't, any other part may still draw
        missed.andNot(done);
        for (int c = missed.nextSetBit(0); c >= 0; c = missed.nextSetBit(c + 1)) {
            for (GlyphProvider part : parts) {
                UnbakedGlyph glyph = part.getGlyph(c);
                if (glyph == null) continue;
                if (found != null) found.accept(part, c, glyph);
                break;
            }
        }
    }
}
