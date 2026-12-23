package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.device.SurfaceException;
import com.mojang.renderpearl.frontend.FrontendGpuSurface;
import net.minecraft.client.Minecraft;
import org.lwjgl.system.Platform;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.Vantix;
import vantix.vk.Show;

/** See {@link Show}. A minimized window gets no picture, and gives the screen back when it had it for itself. */
@Mixin(Minecraft.class)
public abstract class LateScreenMixin {
    @Shadow @Final private Window window;
    @Shadow private boolean windowSurfaceNeedsReconfiguring;
    @Shadow private boolean surfaceIsInvalid;

    /** The place on the screen is still to be asked for. */
    @Unique private boolean vantix$owed;

    /** The other thread may be about to find out. The next picture is early enough. */
    @WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;isSuboptimal()Z"))
    private boolean vantix$changed(GpuSurface surface, Operation<Boolean> changed) { return !Show.busy() && changed.call(surface); }

    @WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;acquireNextTexture()V"))
    private void vantix$later(GpuSurface surface, Operation<Void> ask) throws SurfaceException {
        if (window.isIconified()) {
            if (Platform.get() == Platform.WINDOWS && window.isExclusiveFullscreen() && surface instanceof FrontendGpuSurface front && front.backend instanceof Show.Screen screen) screen.vantix$release();
            return;
        }
        if (Show.away()) vantix$owed = true;
        else ask.call(surface);
    }

    /** The second question is whether there's a place to put the picture. */
    @WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;isAcquired()Z", ordinal = 1))
    private boolean vantix$now(GpuSurface surface, Operation<Boolean> has) {
        if (vantix$owed) {
            vantix$owed = false;
            try {
                surface.acquireNextTexture();
            } catch (SurfaceException e) {
                Vantix.LOG.debug("The window changed, so this picture isn't shown", e);
                surfaceIsInvalid = windowSurfaceNeedsReconfiguring = true;
            }
        }
        return has.call(surface);
    }

    @Inject(method = "renderFrame", at = @At("TAIL"))
    private void vantix$done(boolean moving, CallbackInfo ci) { Show.frame(); }
}
