package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.look.Fogs;
import vantix.look.HeldLight;

/** Shaders add the light you hold, make fog smooth, and measure fog straight ahead while that's the shape you picked. */
@Mixin(targets = "net.minecraft.client.renderer.ShaderManager$CompilationCache")
public abstract class FlatFogMixin {
    @ModifyReturnValue(method = "getShaderSource", at = @At("RETURN"))
    private String vantix$flat(String source, @Local(argsOnly = true) Identifier id) {
        source = HeldLight.shader(source);
        if (Fogs.smooth()) source = Fogs.smooth(source);
        return Fogs.flat() ? Fogs.flat(id.getPath(), source) : source;
    }
}
