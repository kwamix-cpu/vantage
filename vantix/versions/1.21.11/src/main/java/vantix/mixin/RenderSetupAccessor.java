package vantix.mixin;

import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(RenderSetup.class)
public interface RenderSetupAccessor {
    @Accessor("textures") Map<String, ?> vantix$textures();
    @Accessor("textureTransform") TextureTransform vantix$transform();
    @Accessor("layeringTransform") LayeringTransform vantix$layer();
    @Accessor("outputTarget") OutputTarget vantix$target();
}
