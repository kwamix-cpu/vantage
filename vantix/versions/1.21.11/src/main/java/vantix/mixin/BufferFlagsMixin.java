package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.opengl.BufferStorage;
import com.mojang.blaze3d.opengl.DirectStateAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** See {@link CoherentMixin}. */
@Mixin(BufferStorage.Immutable.class)
public abstract class BufferFlagsMixin {
    @ModifyArg(method = "tryMapBufferPersistent", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/opengl/DirectStateAccess;mapBufferRange(IJJII)Ljava/nio/ByteBuffer;"), index = 3)
    private int vantix$flags(int flags) { return flags & ~16 | 128; }

    @WrapWithCondition(method = "method_71020", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/opengl/DirectStateAccess;flushMappedBufferRange(IJJI)V"))
    private static boolean vantix$untold(DirectStateAccess access, int buffer, long from, long length, int usage) { return false; }
}
