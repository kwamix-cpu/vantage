package vantage.mixin;

import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Times what arrives from the server. Only looks: the connection itself is left as the game made it. */
@Mixin(Connection.class)
public abstract class ConnectionMixin {
    /** Every received packet, on the network thread as it arrives: hit registration times the server's damage events here. */
    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void vantage$onRead(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        // never let a Vantage error escape here: it would break the packet (position, knockback...) it rode in on
        try {
            vantage.net.LinkHealth.onPacket((Connection) (Object) this, packet);
            vantage.combat.HitReg.onPacket(packet);
            vantage.combat.KitStats.onPacket(packet);
            vantage.combat.FightTracker.onPacket(packet);
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("hit registration packet hook failed", t);
        }
    }
}
