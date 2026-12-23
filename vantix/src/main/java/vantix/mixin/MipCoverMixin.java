package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * How much of a leaf or plant texture is solid, which the game measures again and again to make its small versions. It read four
 * pixels and tried sixteen points for each pixel. Rows are read once here, and squares that are all solid or all clear are counted whole.
 */
@Mixin(MipmapGenerator.class)
public abstract class MipCoverMixin {
    /** Closer than this to the limit, rounding could decide, so all sixteen points are tried. */
    @Unique private static final float vantix$NEAR = 1e-5F;

    @WrapMethod(method = "alphaTestCoverage")
    private static float vantix$cover(NativeImage image, float limit, float scale, Operation<Float> slowly) {
        int w = image.getWidth(), h = image.getHeight();
        if (w < 2 || h < 2) return slowly.call(image, limit, scale);
        float[] top = new float[w], low = new float[w];
        vantix$row(image, 0, scale, top);
        long solid = 0;
        for (int y = 1; y < h; y++) {
            vantix$row(image, y, scale, low);
            for (int x = 1; x < w; x++) {
                float a = top[x - 1], b = top[x], c = low[x - 1], d = low[x];
                if (Math.min(Math.min(a, b), Math.min(c, d)) > limit + vantix$NEAR) solid += 16;
                else if (Math.max(Math.max(a, b), Math.max(c, d)) >= limit - vantix$NEAR) solid += vantix$points(a, b, c, d, limit);
            }
            float[] t = top;
            top = low;
            low = t;
        }
        return solid / 16F / ((w - 1) * (h - 1));
    }

    @Unique private static void vantix$row(NativeImage image, int y, float scale, float[] to) {
        for (int x = 0; x < to.length; x++) to[x] = Math.clamp((image.getPixel(x, y) >>> 24) / 255F * scale, 0F, 1F);
    }

    /** The game's own sixteen points, in the same steps so they round the same. */
    @Unique private static int vantix$points(float a, float b, float c, float d, float limit) {
        int n = 0;
        for (int j = 0; j < 4; j++) {
            float fy = (j + 0.5F) / 4;
            for (int i = 0; i < 4; i++) {
                float fx = (i + 0.5F) / 4;
                if (a * (1 - fx) * (1 - fy) + b * fx * (1 - fy) + c * (1 - fx) * fy + d * fx * fy > limit) n++;
            }
        }
        return n;
    }
}
