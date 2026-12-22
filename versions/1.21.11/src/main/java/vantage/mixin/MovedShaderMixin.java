package vantage.mixin;

import com.mojang.blaze3d.shaders.ShaderType;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.vantix.Shaders;

/** Vantix's shaders are the game's own, changed as they are asked for. */
@Mixin(targets = "net.minecraft.client.renderer.ShaderManager$CompilationCache")
public abstract class MovedShaderMixin {
    @Shadow public abstract String getShaderSource(Identifier id, ShaderType type);

    @Inject(method = "getShaderSource", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$moved(Identifier id, ShaderType type, CallbackInfoReturnable<String> cir) {
        if (!id.getNamespace().equals("vantage") || !id.getPath().startsWith(Shaders.MOVED)) return;
        String[] of = id.getPath().substring(Shaders.MOVED.length()).split("/", 2);
        cir.setReturnValue(Shaders.moved(getShaderSource(Identifier.fromNamespaceAndPath(of[0], of[1]), type)));
    }
}
