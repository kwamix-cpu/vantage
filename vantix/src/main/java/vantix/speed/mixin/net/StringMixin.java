package vantix.speed.mixin.net;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import net.minecraft.network.Utf8String;
import net.minecraft.network.VarInt;
import org.spongepowered.asm.mixin.Mixin;

/** Text in packets, written to where it goes without a buffer in between. */
@Mixin(Utf8String.class)
abstract class StringMixin {
    @WrapMethod(method = "write")
    private static void vantix$write(ByteBuf to, CharSequence text, int max, Operation<Void> game) {
        int bytes;
        if (text.length() > max || (bytes = ByteBufUtil.utf8Bytes(text)) > ByteBufUtil.utf8MaxBytes(max)) {
            // it says what's wrong
            game.call(to, text, max);
            return;
        }
        VarInt.write(to, bytes);
        ByteBufUtil.reserveAndWriteUtf8(to, text, bytes);
    }
}
