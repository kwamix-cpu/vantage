package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Whether the window is minimised is asked of the system in every frame, which is slow on some. Twenty times a second is enough. */
@Mixin(GameRenderer.class)
public abstract class WindowAskMixin {
    @Unique private long vantix$asked = System.nanoTime() - 1_000_000_000L;
    @Unique private boolean vantix$small;

    @WrapOperation(method = "extractWindow", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;isIconified()Z"))
    private boolean vantix$sometimes(Window window, Operation<Boolean> ask) {
        long now = System.nanoTime();
        if (now - vantix$asked >= 50_000_000) {
            vantix$asked = now;
            vantix$small = ask.call(window);
        }
        return vantix$small;
    }
}
