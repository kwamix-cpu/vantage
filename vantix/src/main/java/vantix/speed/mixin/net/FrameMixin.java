package vantix.speed.mixin.net;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.BandwidthDebugMonitor;
import net.minecraft.network.Varint21FrameDecoder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/** Cuts what comes in into packets, without copying each. */
@Mixin(Varint21FrameDecoder.class)
abstract class FrameMixin {
    @Shadow @Final private BandwidthDebugMonitor monitor;

    @WrapMethod(method = "decode")
    private void vantix$cut(ChannelHandlerContext ctx, ByteBuf in, List<Object> out, Operation<Void> game) {
        int at = in.readerIndex(), n = in.readableBytes(), length = 0, head = 0;
        byte b;
        do {
            if (head == n) return;
            if (head == 3) {
                game.call(ctx, in, out);
                return;
            }
            b = in.getByte(at + head);
            length |= (b & 127) << 7 * head++;
        } while (b < 0);
        if (length == 0) {
            // both of these are wrong, and it says so
            game.call(ctx, in, out);
            return;
        }
        if (n - head < length) return;
        if (monitor != null) monitor.onReceive(length + head);
        in.skipBytes(head);
        out.add(in.readRetainedSlice(length));
    }
}
