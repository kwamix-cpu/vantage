package vantix.speed.mixin.many;

import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.configuration.ServerConfigurationPacketListener;
import net.minecraft.network.protocol.configuration.ServerboundAcceptCodeOfConductPacket;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Goes on with someone's joining on the world's thread, as for the other answers, and not on the network's. */
@Mixin(ServerConfigurationPacketListenerImpl.class)
abstract class JoinMixin extends ServerCommonPacketListenerImpl {
    private JoinMixin() { super(null, null, null); }

    @Inject(method = "handleAcceptCodeOfConduct", at = @At("HEAD"))
    private void vantix$there(ServerboundAcceptCodeOfConductPacket packet, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(packet, (ServerConfigurationPacketListener) this, server.packetProcessor());
    }
}
