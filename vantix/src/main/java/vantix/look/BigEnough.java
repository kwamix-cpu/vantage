package vantix.look;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;

/**
 * One tiny or oddly sized texture in a pack turns the smooth far away textures of the whole game down, because all of them share a sheet.
 * Here such a texture is made two, four or more times as big, with the same look, so the others keep their quality.
 */
public final class BigEnough {
    /** The longest side a texture may get, and how many pixels all of them together. */
    private static final int LONGEST = 1024;
    private static final long PIXELS = 1L << 26;

    /** How many times bigger than in the pack a texture is now. */
    public interface Times {
        int vantix$times();
        void vantix$times(int n);
    }

    private record Was(SpriteContents sprite, NativeImage image) {}

    private final List<Was> grown = new ArrayList<>();

    private static int even(SpriteContents s) { return Integer.lowestOneBit(s.width() | s.height()); }

    /** How many times it may be made bigger. Moving textures and special kinds stay as they are. */
    private static int room(SpriteContents s) {
        NativeImage i = s.originalImage;
        int longest = Math.max(s.width(), s.height());
        if (s.isAnimated() || longest > LONGEST || i.format() != NativeImage.Format.RGBA || i.getWidth() != s.width() || i.getHeight() != s.height()) return 1;
        return Integer.highestOneBit(LONGEST / longest);
    }

    /** Grows what needs it, or gives null if nothing would get better. */
    public static BigEnough grow(List<SpriteContents> sprites, int levels) {
        int want = 1 << levels, now = want;
        for (SpriteContents s : sprites) now = Math.min(now, even(s));
        if (now == want) return null;
        for (SpriteContents s : sprites) {
            int even = even(s);
            if (even < want) want = (int) Math.min(want, (long) even * room(s));
        }
        if (want <= now) return null;
        long pixels = 0;
        for (SpriteContents s : sprites) {
            long n = want / even(s);
            if (n > 1) pixels += n * n * s.width() * s.height();
        }
        if (pixels > PIXELS) return null;
        BigEnough all = new BigEnough();
        try {
            for (SpriteContents s : sprites) if (even(s) < want) all.grow(s, want / even(s));
        } catch (RuntimeException | OutOfMemoryError e) {
            all.back();
            return null;
        }
        return all;
    }

    private void grow(SpriteContents s, int n) {
        NativeImage from = s.originalImage, to = new NativeImage(from.getWidth() * n, from.getHeight() * n, false);
        for (int y = 0; y < from.getHeight(); y++) {
            for (int x = 0; x < from.getWidth(); x++) to.fillRect(x * n, y * n, n, n, from.getPixel(x, y));
        }
        grown.add(new Was(s, from));
        put(s, to, n);
    }

    private static void put(SpriteContents s, NativeImage image, int times) {
        s.width = image.getWidth();
        s.height = image.getHeight();
        s.originalImage = image;
        s.byMipLevel = new NativeImage[] {image};
        ((Times) s).vantix$times(times);
    }

    /** They didn't fit on the sheet, so they're as small as before again. */
    public void back() {
        for (Was w : grown) {
            NativeImage big = w.sprite.originalImage;
            put(w.sprite, w.image, 1);
            big.close();
        }
        grown.clear();
    }

    public void done() {
        for (Was w : grown) w.image.close();
        grown.clear();
    }
}
