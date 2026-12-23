package vantix.mixin.vk;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.Vantix;
import vantix.start.NoShaders;
import vantix.vulkan.Gpu;

/** Iris without shaders, as those only work with OpenGL. What the player picked stays for the next time with that. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.Iris", remap = false)
public abstract class IrisMixin {
    @Shadow(remap = false) private static void setShadersDisabled() { throw new AssertionError(); }

    /** It asks the card for OpenGL's own errors, which there are none of. */
    @Inject(method = "setDebug", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vantix$quiet(CallbackInfo ci) {
        if (Gpu.now() == null) return;
        try {
            Class.forName("net.irisshaders.iris.gl.GLDebug").getMethod("reloadDebugState").invoke(null);
        } catch (ReflectiveOperationException e) {
            Vantix.LOG.warn("Iris may not work with Vulkan", e);
        }
        ci.cancel();
    }

    @Inject(method = "loadShaderpack", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vantix$none(CallbackInfo ci) {
        if (Gpu.now() == null) return;
        setShadersDisabled();
        ci.cancel();
    }

    @Inject(method = "toggleShaders", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vantix$say(CallbackInfo ci) {
        if (Gpu.now() == null) return;
        Minecraft.getInstance().setScreen(NoShaders.screen(null));
        ci.cancel();
    }
}
