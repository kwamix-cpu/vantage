package vantix.speed.mixin.net;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.codec.MessageToByteEncoder;
import net.minecraft.network.VarInt;
import net.minecraft.network.Varint21LengthFieldPrepender;
import org.spongepowered.asm.mixin.Mixin;

/** Sends the length of a big packet by itself in front of it, and doesn't copy the packet behind it. */
@Mixin(Varint21LengthFieldPrepender.class)
abstract class PrependMixin extends MessageToByteEncoder<ByteBuf> {
    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (!(msg instanceof ByteBuf body) || body.readableBytes() < 2048 || body.readableBytes() >= 1 << 21) {
            super.write(ctx, msg, promise);
            return;
        }
        ctx.write(VarInt.write(ctx.alloc().ioBuffer(3), body.readableBytes()), ctx.voidPromise());
        ctx.write(body, promise);
    }
}
