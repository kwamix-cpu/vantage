package vantix.compat;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.renderer.texture.AbstractTexture;

import java.nio.ByteBuffer;

/** A big texture with maps on it. */
public final class MapSheet extends AbstractTexture {
    public final int side;

    public MapSheet(String name, int side) {
        this.side = side;
        var device = RenderSystem.getDevice();
        // to be drawn with, and written to
        texture = device.createTexture(name, 5, TextureFormat.RGBA8, side, side, 1, 1);
        textureView = device.createTextureView(texture);
        sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
    }

    public void write(ByteBuffer pixels, int x, int y, int width, int height) {
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, pixels, NativeImage.Format.RGBA, 0, 0, x, y, width, height);
    }
}
