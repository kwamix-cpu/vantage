package vantix.pack;

import com.mojang.blaze3d.font.UnbakedGlyph;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.gui.font.providers.UnihexProvider;
import org.jspecify.annotations.Nullable;

import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * The pixels of the fallback font: tens of thousands of characters, nearly all of them never drawn. They are kept packed
 * in blocks of 256, and a character's pixels are only unpacked when it is drawn for the first time.
 */
public final class HexGlyphs {
    private static final int ROWS = 16, ROW_BYTES = 4, BLOCK = 256 * ROWS * ROW_BYTES;

    /** One character as the game reads it from the font. */
    public interface Source {
        UnihexProvider.LineData vantix$rows();

        int vantix$left();

        int vantix$right();
    }

    public interface Maker {
        UnbakedGlyph make(UnihexProvider.LineData rows, int left, int right);
    }

    /** The first and last column of each character, 0 columns for the ones that aren't there, and all their rows. */
    private record Block(long[] there, short[] columns, byte[] rows) {
        boolean has(int place) {
            return (there[place >> 6] >> place & 1) != 0;
        }
    }

    private final Int2ObjectOpenHashMap<Block> blocks = new Int2ObjectOpenHashMap<>();
    private final Maker maker;
    private int count;

    public HexGlyphs(Maker maker) {
        this.maker = maker;
    }

    /** Packs the 256 characters from first on; those that aren't in the font are null. */
    public void add(int first, Source[] glyphs) {
        long[] there = new long[4];
        short[] columns = new short[256];
        byte[] rows = new byte[BLOCK];
        for (int i = 0; i < 256; i++) {
            Source glyph = glyphs[i];
            if (glyph == null) continue;
            count++;
            there[i >> 6] |= 1L << i;
            columns[i] = (short) UnihexProvider.Dimensions.pack(glyph.vantix$left(), glyph.vantix$right());
            for (int row = 0; row < ROWS; row++) {
                int line = glyph.vantix$rows().line(row);
                // the same byte of every row together: that packs best
                for (int b = 0; b < ROW_BYTES; b++) rows[b * 256 * ROWS + i * ROWS + row] = (byte) (line >>> 24 - 8 * b);
            }
        }
        blocks.put(first >> 8, new Block(there, columns, pack(rows)));
    }

    public @Nullable UnbakedGlyph get(int character) {
        Block block = blocks.get(character >> 8);
        int place = character & 255;
        if (block == null || !block.has(place)) return null;
        short columns = block.columns[place];
        return maker.make(new Rows(block, place), UnihexProvider.Dimensions.left(columns), UnihexProvider.Dimensions.right(columns));
    }

    public IntSet characters() {
        IntOpenHashSet all = new IntOpenHashSet(count);
        blocks.forEach((high, block) -> {
            for (int i = 0; i < 256; i++) if (block.has(i)) all.add(high << 8 | i);
        });
        return all;
    }

    /** A character's rows, unpacked when the first of them is read. */
    private static final class Rows implements UnihexProvider.LineData {
        private final Block block;
        private final int place;
        private int @Nullable [] lines;

        Rows(Block block, int place) {
            this.block = block;
            this.place = place;
        }

        @Override
        public int line(int row) {
            int[] lines = this.lines;
            if (lines == null) {
                byte[] all = unpack(block.rows);
                lines = new int[ROWS];
                for (int r = 0; r < ROWS; r++) {
                    for (int b = 0; b < ROW_BYTES; b++) lines[r] |= (all[b * 256 * ROWS + place * ROWS + r] & 255) << 24 - 8 * b;
                }
                this.lines = lines;
            }
            return lines[row];
        }

        /** The game only asks this to find the first and last column, which are known here. */
        @Override
        public int bitWidth() {
            return 32;
        }
    }

    private static byte[] pack(byte[] rows) {
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
        try {
            deflater.setInput(rows);
            deflater.finish();
            byte[] out = new byte[BLOCK + 64];
            int length = 0;
            while (!deflater.finished()) length += deflater.deflate(out, length, out.length - length);
            return java.util.Arrays.copyOf(out, length);
        } finally {
            deflater.end();
        }
    }

    private static byte[] unpack(byte[] packed) {
        Inflater inflater = new Inflater(true);
        try {
            // raw data needs one more byte after its end
            inflater.setInput(java.util.Arrays.copyOf(packed, packed.length + 1));
            byte[] rows = new byte[BLOCK];
            int length = 0;
            while (length < BLOCK) {
                int read = inflater.inflate(rows, length, BLOCK - length);
                if (read == 0) throw new IllegalStateException("The font's block ends early");
                length += read;
            }
            return rows;
        } catch (DataFormatException e) {
            throw new IllegalStateException(e);
        } finally {
            inflater.end();
        }
    }
}
