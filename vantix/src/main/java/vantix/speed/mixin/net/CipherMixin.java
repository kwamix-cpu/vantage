package vantix.speed.mixin.net;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.CipherBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Decrypt;

import javax.crypto.Cipher;
import javax.crypto.ShortBufferException;

@Mixin(CipherBase.class)
abstract class CipherMixin {
    @Unique private Decrypt vantix$read;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$made(Cipher cipher, CallbackInfo ci) { vantix$read = Decrypt.like(cipher); }

    @WrapMethod(method = "decipher")
    private ByteBuf vantix$decipher(ChannelHandlerContext ctx, ByteBuf in, Operation<ByteBuf> game) throws ShortBufferException {
        if (vantix$read == null) return game.call(ctx, in);
        int n = in.readableBytes();
        in.readBytes(vantix$read.room(n), 16, n);
        ByteBuf out = ctx.alloc().heapBuffer(n);
        vantix$read.read(n, out.array(), out.arrayOffset());
        return out.writerIndex(n);
    }
}
