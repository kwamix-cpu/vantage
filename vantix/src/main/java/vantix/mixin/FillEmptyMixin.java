package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import org.spongepowered.asm.mixin.Mixin;

/**
 * The clear pixels of a texture get the colour of the nearest one that isn't, so edges look right from far away. The game puts every pixel
 * of the texture in its queue. Here only those next to a clear one are, and rows are read once.
 */
@Mixin(TextureUtil.class)
public abstract class FillEmptyMixin {
    @WrapMethod(method = "solidify")
    private static void vantix$fill(NativeImage image, Operation<Void> slowly) {
        int w = image.getWidth(), h = image.getHeight(), size = w * h;
        int[] colors = new int[size];
        int clear = 0;
        for (int y = 0, i = 0; y < h; y++) {
            for (int x = 0; x < w; x++, i++) {
                int c = image.getPixel(x, y);
                // a clear pixel is 0 until it's reached, and then has a mark that isn't written to the texture
                if (c >>> 24 != 0) colors[i] = c;
                else clear++;
            }
        }
        if (clear == 0) return;
        int[] queue = new int[size];
        int to = 0;
        // column by column, like the game, so that the same pixel wins when two are as near
        for (int x = 0; x < w; x++) {
            for (int y = 0, i = x; y < h; y++, i += w) {
                if (colors[i] == 0) continue;
                if (x + 1 < w && colors[i + 1] == 0 || x > 0 && colors[i - 1] == 0 || y + 1 < h && colors[i + w] == 0 || y > 0 && colors[i - w] == 0) queue[to++] = i;
            }
        }
        for (int from = 0; from < to; from++) {
            int i = queue[from], x = i % w, c = colors[i] | 0x01000000;
            if (x + 1 < w && colors[i + 1] == 0) colors[queue[to++] = i + 1] = c;
            if (x > 0 && colors[i - 1] == 0) colors[queue[to++] = i - 1] = c;
            if (i + w < size && colors[i + w] == 0) colors[queue[to++] = i + w] = c;
            if (i >= w && colors[i - w] == 0) colors[queue[to++] = i - w] = c;
        }
        for (int y = 0, i = 0; y < h; y++) {
            for (int x = 0; x < w; x++, i++) if (image.getPixel(x, y) >>> 24 == 0) image.setPixel(x, y, colors[i] & 0xFFFFFF);
        }
    }
}
