package vantix.draw;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Whether a texture has spots that are half see-through. Without them it doesn't have to be sorted or mixed. */
public interface Soft {
    boolean vantix$soft();

    static boolean is(TextureAtlasSprite sprite) { return !(sprite.contents() instanceof Soft s) || s.vantix$soft(); }
}
