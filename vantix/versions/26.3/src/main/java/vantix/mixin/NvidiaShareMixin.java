package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.config.Prefs;

/** The game shares no memory with NVIDIA cards since 26.3, as that made some of them stutter. Others lose frames by it. */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlDevice")
public abstract class NvidiaShareMixin {
    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/opengl/GlHeuristics;isNvidia()Z"), require = 0)
    private boolean vantix$share(boolean nvidia) { return nvidia && !Prefs.Performance.NVIDIA_SHARE.on(); }
}
