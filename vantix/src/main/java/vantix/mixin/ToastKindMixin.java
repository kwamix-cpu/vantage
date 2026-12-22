package vantix.mixin;

import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.look.Shown;

@Mixin(ToastManager.class)
public abstract class ToastKindMixin {
    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void vantix$kind(Toast toast, CallbackInfo ci) { if (!Shown.toast(toast)) ci.cancel(); }
}
