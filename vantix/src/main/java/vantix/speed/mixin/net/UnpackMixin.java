package vantix.speed.mixin.net;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.CompressionDecoder;
import net.minecraft.network.VarInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.speed.Unpack;

import java.util.List;

/** Packed packets go through {@link Unpack}. The game's way does those that are wrong, and says so. */
@Mixin(CompressionDecoder.class)
abstract class UnpackMixin {
    @Shadow private int threshold;
    @Shadow private boolean validateDecompressed;
    @Unique private Unpack vantix$unpack;
    @Unique private byte[] vantix$in;

    @WrapMethod(method = "decode")
    private void vantix$decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out, Operation<Void> game) {
        int start = in.readerIndex(), size = VarInt.read(in), n = in.readableBytes();
        if (size == 0) {
            out.add(in.readRetainedSlice(n));
            return;
        }
        if (size < 0 || size > CompressionDecoder.MAXIMUM_UNCOMPRESSED_LENGTH || validateDecompressed && size < threshold) {
            in.readerIndex(start);
            game.call(ctx, in, out);
            return;
        }
        if (vantix$unpack == null) vantix$unpack = new Unpack();
        byte[] bytes;
        int at = 0;
        if (in.hasArray()) {
            bytes = in.array();
            at = in.arrayOffset() + in.readerIndex();
        } else {
            bytes = vantix$in;
            if (bytes == null || bytes.length < n) vantix$in = bytes = new byte[Math.max(8192, n + n / 4)];
            in.getBytes(in.readerIndex(), bytes, 0, n);
        }
        ByteBuf to = ctx.alloc().heapBuffer(size);
        if (vantix$unpack.unpack(bytes, at, at + n, to.array(), to.arrayOffset(), size)) {
            in.skipBytes(n);
            out.add(to.writerIndex(size));
            return;
        }
        to.release();
        in.readerIndex(start);
        game.call(ctx, in, out);
    }
}
