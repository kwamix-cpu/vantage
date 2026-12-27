package vantage.combat;

import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioSocketChannel;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class BetterHitRegTest {
    @Test void theThreadThatSendsHitsGoesFirst() throws Exception {
        var group = new NioEventLoopGroup(1, (java.util.concurrent.ThreadFactory) r -> new Thread(r, "like the game's own"));
        try (var server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            var before = new CompletableFuture<Integer>();
            var after = new CompletableFuture<Integer>();
            new Bootstrap().group(group).channel(NioSocketChannel.class).handler(new ChannelInboundHandlerAdapter() {
                @Override public void channelActive(ChannelHandlerContext ctx) {
                    before.complete(Thread.currentThread().getPriority());
                    BetterHitReg.onChannelActive(ctx.channel());
                    after.complete(Thread.currentThread().getPriority());
                }
            }).connect(server.getLocalSocketAddress());
            assertTrue(before.get(5, TimeUnit.SECONDS) < Thread.MAX_PRIORITY);
            assertEquals(Thread.MAX_PRIORITY, after.get(5, TimeUnit.SECONDS));
        } finally {
            group.shutdownGracefully(0, 1, TimeUnit.SECONDS);
        }
    }
}
