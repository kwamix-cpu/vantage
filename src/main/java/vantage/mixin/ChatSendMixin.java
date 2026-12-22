package vantage.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.tweaks.WordFilter;

/** Stops a message with one of your own stopped words before it's sent. */
@Mixin(ClientPacketListener.class)
public abstract class ChatSendMixin {
    @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$stop(String message, CallbackInfo ci) {
        if (WordFilter.stops(message)) ci.cancel();
    }
}
