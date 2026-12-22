package vantix.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Deque;
import java.util.List;

/** Nothing to do for pop-up messages while there are none. */
@Mixin(ToastManager.class)
public abstract class ToastIdleMixin {
    @Shadow @Final private List<?> visibleToasts;
    @Shadow @Final private Deque<Toast> queued;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void vantix$idle(CallbackInfo ci) {
        if (visibleToasts.isEmpty() && queued.isEmpty() && !vantix$music()) ci.cancel();
    }

    @Unique private boolean vantix$music() {
        return Minecraft.getInstance().options.musicToast().get().renderToast();
    }
}
