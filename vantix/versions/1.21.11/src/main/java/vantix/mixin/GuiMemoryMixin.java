package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.CommandEncoder;
import net.minecraft.client.gui.render.GuiRenderer;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.ByteBuffer;
import java.util.IdentityHashMap;
import java.util.Map;

/** The game opens and closes the graphics card's memory for every piece of a menu. Here it stays open until all pieces are in. */
@Mixin(GuiRenderer.class)
public abstract class GuiMemoryMixin {
    @Unique private final Map<GpuBuffer, GpuBuffer.MappedView> vantix$open = new IdentityHashMap<>();

    @WrapOperation(method = "recordDraws", require = 0, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;mapBuffer(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;ZZ)Lcom/mojang/blaze3d/buffers/GpuBuffer$MappedView;"))
    private GpuBuffer.MappedView vantix$piece(CommandEncoder card, GpuBufferSlice piece, boolean read, boolean write, Operation<GpuBuffer.MappedView> open) {
        ByteBuffer all = vantix$open.computeIfAbsent(piece.buffer(), b -> open.call(card, b.slice(), read, write)).data();
        ByteBuffer part = MemoryUtil.memSlice(all, (int) piece.offset(), (int) piece.length());
        return new GpuBuffer.MappedView() {
            @Override public ByteBuffer data() { return part; }
            @Override public void close() {}
        };
    }

    @WrapMethod(method = "recordDraws")
    private void vantix$close(Operation<Void> record) {
        try {
            record.call();
        } finally {
            vantix$open.values().forEach(GpuBuffer.MappedView::close);
            vantix$open.clear();
        }
    }
}
