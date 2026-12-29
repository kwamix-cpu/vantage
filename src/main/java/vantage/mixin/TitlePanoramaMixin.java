package vantage.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.CubeMap;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Puts the picked background in place of the title screen's own picture (2.0.0). From Aurora Client (MIT, Kalib): Minecraft keeps
 * doing the turning and the drawing, only the texture is another one. require = 0: without it you get Minecraft's own.
 */
@Mixin(CubeMap.class)
public abstract class TitlePanoramaMixin {
    @ModifyExpressionValue(method = "render", require = 0, at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/CubeMap;location:Lnet/minecraft/resources/Identifier;"))
    private Identifier vantage$scene(Identifier original) {
        if (!original.getNamespace().equals("minecraft") || !original.getPath().equals("textures/gui/title/background/panorama")) return original;
        return vantage.ui.Scenes.texture(original);
    }
}
