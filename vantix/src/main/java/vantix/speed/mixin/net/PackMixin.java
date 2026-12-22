package vantix.speed.mixin.net;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.CompressionDecoder;
import net.minecraft.network.CompressionEncoder;
import net.minecraft.network.VarInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.speed.Pack;

@Mixin(CompressionEncoder.class)
abstract class PackMixin {
    @Shadow private int threshold;
    @Unique private Pack vantix$pack;
    @Unique private byte[] vantix$in;

    @WrapMethod(method = "encode")
    private void vantix$encode(ChannelHandlerContext ctx, ByteBuf in, ByteBuf out, Operation<Void> game) {
        int n = in.readableBytes();
        if (n < threshold || n == 0 || n > CompressionDecoder.MAXIMUM_UNCOMPRESSED_LENGTH) {
            game.call(ctx, in, out);
            return;
        }
        if (vantix$pack == null) vantix$pack = new Pack();
        byte[] bytes = vantix$in;
        if (bytes == null || bytes.length < n) vantix$in = bytes = new byte[Math.max(8192, n + n / 4)];
        in.readBytes(bytes, 0, n);
        int packed = vantix$pack.pack(bytes, n);
        VarInt.write(out, n);
        out.writeBytes(vantix$pack.result(), 0, packed);
    }
}
