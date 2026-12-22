package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.look.Fogs;

/** The same for the shaders of the world, which come another way here. */
@Mixin(ShaderLoader.class)
public abstract class FlatFogTerrainMixin {
    @ModifyReturnValue(method = "getShaderSource", at = @At("RETURN"), remap = false)
    private static String vantix$flat(String source, @Local(argsOnly = true) Identifier id) { return Fogs.flat() ? Fogs.flat(id.getPath(), source) : source; }
}
