package vantix.mixin.vk;

import com.mojang.renderpearl.api.pipeline.ShaderSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantix.pack.Lines;

/** The parts that shaders share, see {@link Lines}. */
@Mixin(ShaderSource.CachedIncludeSource.class)
public abstract class PackPartMixin {
    @ModifyVariable(method = "create", at = @At("HEAD"), argsOnly = true)
    private static String vantix$lines(String source) { return Lines.join(source); }
}
