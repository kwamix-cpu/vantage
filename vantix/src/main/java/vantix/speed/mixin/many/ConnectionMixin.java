package vantix.speed.mixin.many;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.netty.channel.ChannelFuture;
import io.netty.channel.EventLoop;
import io.netty.util.concurrent.AbstractEventExecutor;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Connection.class)
abstract class ConnectionMixin {
    /** A packet that isn't to go out yet doesn't wake the network thread. The flush at the end does. */
    @WrapOperation(method = "sendPacket", at = @At(value = "INVOKE", target = "Lio/netty/channel/EventLoop;execute(Ljava/lang/Runnable;)V"))
    private void vantix$later(EventLoop loop, Runnable send, Operation<Void> game, @Local(argsOnly = true) boolean flush) {
        if (!flush && loop instanceof AbstractEventExecutor e) e.lazyExecute(send);
        else game.call(loop, send);
    }

    /** Doesn't hold up the world for a connection that takes its time to close. */
    @WrapOperation(method = "disconnect(Lnet/minecraft/network/DisconnectionDetails;)V", at = @At(value = "INVOKE", target = "Lio/netty/channel/ChannelFuture;awaitUninterruptibly()Lio/netty/channel/ChannelFuture;"))
    private ChannelFuture vantix$close(ChannelFuture closing, Operation<ChannelFuture> game) {
        if (closing.channel().eventLoop().inEventLoop()) return closing;
        closing.awaitUninterruptibly(250);
        return closing;
    }
}
