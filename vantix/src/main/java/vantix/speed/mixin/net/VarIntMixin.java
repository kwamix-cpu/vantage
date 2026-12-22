package vantix.speed.mixin.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/** Numbers in packets, written in one go. Replaced as a whole, as they're far too small and common for anything around them. */
@Mixin(VarInt.class)
abstract class VarIntMixin {
    /**
     * @author KwamiX
     * @reason straight from the highest bit, without trying each size
     */
    @Overwrite
    public static int getByteSize(int value) { return (31 - Integer.numberOfLeadingZeros(value | 1)) / 7 + 1; }

    /**
     * @author KwamiX
     * @reason all bytes at once
     */
    @Overwrite
    public static ByteBuf write(ByteBuf to, int v) {
        if ((v & -1 << 7) == 0) return to.writeByte(v);
        if ((v & -1 << 14) == 0) return to.writeShort((v & 127 | 128) << 8 | v >>> 7);
        int low = (v & 127 | 128) << 8 | v >>> 7 & 127 | 128;
        if ((v & -1 << 21) == 0) return to.writeMedium(low << 8 | v >>> 14);
        low = low << 16 | (v >>> 14 & 127 | 128) << 8 | v >>> 21 & 127;
        if ((v & -1 << 28) == 0) return to.writeInt(low);
        return to.writeInt(low | 128).writeByte(v >>> 28);
    }
}
