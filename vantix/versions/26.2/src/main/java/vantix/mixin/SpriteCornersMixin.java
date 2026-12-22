package vantix.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.Corners;

/** For models whose texture is one of many on a sheet, such as chests and signs. */
@Mixin(SpriteCoordinateExpander.class)
public abstract class SpriteCornersMixin implements Corners {
    @Shadow @Final private VertexConsumer delegate;
    @Shadow @Final private TextureAtlasSprite sprite;

    @Override public boolean vantix$ready() { return Corners.takes(delegate); }

    @Override public void vantix$add(long from, int corners, int stride, Object format) {
        float u = sprite.getU(0), v = sprite.getV(0), w = sprite.getU(1) - u, h = sprite.getV(1) - v;
        long copy = MemoryUtil.nmemAlloc((long) corners * stride);
        MemoryUtil.memCopy(from, copy, (long) corners * stride);
        for (long p = copy + 16, end = copy + (long) corners * stride; p < end; p += stride) {
            MemoryUtil.memPutFloat(p, u + MemoryUtil.memGetFloat(p) * w);
            MemoryUtil.memPutFloat(p + 4, v + MemoryUtil.memGetFloat(p + 4) * h);
        }
        ((Corners) delegate).vantix$add(copy, corners, stride, format);
        MemoryUtil.nmemFree(copy);
    }
}
