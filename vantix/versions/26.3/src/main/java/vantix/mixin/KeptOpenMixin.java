package vantix.mixin;

import com.mojang.renderpearl.backend.opengl.GlBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.ByteBuffer;

/** Memory that stays shared with the graphics card needs no opening and closing around each write. */
@Mixin(GlBuffer.Direct.class)
public abstract class KeptOpenMixin extends GlBuffer {
    @Unique private static final Runnable vantix$NOTHING = () -> {};

    @Shadow protected ByteBuffer mappedBuffer;
    @Shadow private boolean closed;

    private KeptOpenMixin() { super(0, 0L, 0, false); }

    @Inject(method = "map", at = @At("HEAD"), cancellable = true)
    private void vantix$open(long at, long size, boolean read, boolean write, CallbackInfoReturnable<GpuBufferSlice.MappedView> cir) {
        ByteBuffer all = mappedBuffer;
        if (!canPersistentMap || all == null || closed || at < 0L || size < 0L || at + size > all.capacity()) return;
        if (!write && !read || read && (usage() & 1) == 0 || write && (usage() & 2) == 0) return;
        cir.setReturnValue(new GpuBufferSlice.MappedView(slice(at, size), MemoryUtil.memSlice(all, (int) at, (int) size), vantix$NOTHING));
    }
}
