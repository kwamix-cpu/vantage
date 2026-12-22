package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.system.ServerAnswers;

/** The server list shows each server's last answer until the new one is there. */
@Mixin(ServerStatusPinger.class)
public abstract class ServerPingMixin {
    @ModifyVariable(method = "pingServer", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private Runnable vantix$keep(Runnable answered, @Local(argsOnly = true) ServerData server) {
        return () -> {
            ServerAnswers.keep(server);
            answered.run();
        };
    }

    @Inject(method = "pingServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;initiateServerboundStatusConnection(Ljava/lang/String;ILnet/minecraft/network/protocol/status/ClientStatusPacketListener;)V"))
    private void vantix$show(CallbackInfo ci, @Local(argsOnly = true) ServerData server) { ServerAnswers.show(server); }
}
