package vantix.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The small versions of every texture are only needed to fill the graphics card's sheet. The game keeps them all in memory after that. */
@Mixin(TextureAtlas.class)
public abstract class MipReleaseMixin {
    @Inject(method = "upload", at = @At("RETURN"))
    private void vantix$letGo(SpriteLoader.Preparations made, CallbackInfo ci) {
        for (TextureAtlasSprite sprite : made.regions().values()) {
            SpriteContents picture = sprite.contents();
            NativeImage[] sizes = picture.byMipLevel;
            if (sizes.length < 2) continue;
            picture.byMipLevel = new NativeImage[] {sizes[0]};
            for (int i = 1; i < sizes.length; i++) if (sizes[i] != sizes[0]) sizes[i].close();
        }
    }
}
