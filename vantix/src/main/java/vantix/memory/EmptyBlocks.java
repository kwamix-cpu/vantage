package vantix.memory;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.jspecify.annotations.Nullable;

/**
 * Parts of a chunk that are one block throughout, but that the server sent with room for 4096 different ones. Some
 * servers do that for every part that's only air.
 */
public final class EmptyBlocks {
    private EmptyBlocks() {}

    /** The same blocks written the short way, if everything from start to where the reader is now is one block. */
    public static @Nullable FriendlyByteBuf shorter(FriendlyByteBuf sent, int start) {
        int end = sent.readerIndex(), bits = sent.getByte(start);
        if (bits == 0) return null;
        FriendlyByteBuf look = new FriendlyByteBuf(sent.slice(start + 1, end - start - 1));
        int block = 0;
        // with more bits there is no list: the places hold the blocks' own numbers
        if (bits <= 8) {
            int listed = look.readVarInt();
            for (int i = 0; i < listed; i++) {
                int number = look.readVarInt();
                if (i == 0) block = number;
            }
        }
        if (look.readableBytes() % 8 != 0) return null;
        while (look.isReadable()) if (look.readLong() != 0) return null;
        FriendlyByteBuf one = new FriendlyByteBuf(Unpooled.buffer(6));
        one.writeByte(0);
        one.writeVarInt(block);
        return one;
    }
}
