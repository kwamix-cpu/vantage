package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.LateSky;
import vantix.draw.Sharp;

/** Looks at the shaders of the game and of packs as they are read. */
@Mixin(ShaderManager.class)
public abstract class ShaderReadMixin {
    @ModifyExpressionValue(method = {"loadShader", "loadInclude"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;"))
    private static String vantix$read(String text, @Local(argsOnly = true) Identifier file) {
        LateSky.read(file, text);
        return Sharp.quick(text);
    }
}
