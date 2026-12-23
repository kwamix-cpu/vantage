package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.backend.opengl.GlBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.Carry;
import vantix.draw.Small;

import java.nio.ByteBuffer;
import java.util.List;

/** The corners of mobs, items and text go straight to where they're drawn from, instead of by way of a place in between. */
@Mixin(StagedVertexBuffer.class)
public abstract class StagedCopyMixin {
    @Shadow private static CompactVectorArray decodeSortingPoints(StagedVertexBuffer.Draw draw) { throw new AssertionError(); }

    @Unique private final Carry vantix$carry = new Carry();

    @WrapMethod(method = "uploadDrawsToBuffers")
    private void vantix$straight(GpuDevice device, List<StagedVertexBuffer.Draw> draws, GpuBuffer corners, GpuBuffer order, int cornersSize, int orderSize, Operation<Void> usual) {
        if (!vantix$open(corners) || order != null && !vantix$open(order)) {
            usual.call(device, draws, corners, order, cornersSize, orderSize);
            return;
        }
        // OpenGL draws right away, Vulkan only once the picture is sent
        boolean later = Carry.HELP && cornersSize >= Carry.WORTH && corners instanceof VulkanGpuBuffer;
        GpuBufferSlice.MappedView into = Small.open(corners.slice(0L, cornersSize));
        long start = MemoryUtil.memAddress(into.data(), 0);
        for (StagedVertexBuffer.Draw draw : draws) {
            if (draw.isEmpty()) continue;
            long at = start + draw.vertexOffset;
            if (draw.vertexOffset + draw.vertexBufferSize > cornersSize) throw new IndexOutOfBoundsException(draw.vertexOffset + " + " + draw.vertexBufferSize + " > " + cornersSize);
            for (ByteBufferBuilder.Result part : draw.vertexBufferSlices) {
                ByteBuffer from = part.byteBuffer();
                int size = from.remaining();
                if (later) vantix$carry.add(MemoryUtil.memAddress(from), at, size);
                else MemoryUtil.memCopy(MemoryUtil.memAddress(from), at, size);
                at += size;
            }
        }
        if (later) {
            List<StagedVertexBuffer.Draw> sent = List.copyOf(draws);
            vantix$carry.send(() -> {
                into.close();
                vantix$free(sent);
            });
        } else {
            into.close();
        }
        if (order != null) {
            try (GpuBufferSlice.MappedView view = Small.open(order.slice(0L, orderSize))) {
                for (StagedVertexBuffer.Draw draw : draws) {
                    if (draw.isEmpty() || draw.quadSorting == null) continue;
                    new MeshData.SortState(decodeSortingPoints(draw), draw.indexType()).writeSortedIndexBuffer(view.data().position(draw.indexOffset), draw.quadSorting);
                }
            }
        }
        if (!later) vantix$free(draws);
    }

    @Unique
    private static void vantix$free(List<StagedVertexBuffer.Draw> draws) {
        for (StagedVertexBuffer.Draw draw : draws) if (!draw.isEmpty()) draw.freeVertexData();
    }

    @Unique
    private static boolean vantix$open(GpuBuffer buffer) {
        return (buffer.usage() & GpuBuffer.USAGE_MAP_WRITE) != 0 && (buffer instanceof VulkanGpuBuffer.Direct || buffer instanceof GlBuffer.Direct);
    }

    /** New corners may move the memory that the old ones are still carried from. */
    @Inject(method = "getVertexBuilder", at = @At("HEAD"))
    private void vantix$next(StagedVertexBuffer.Draw draw, CallbackInfoReturnable<VertexConsumer> cir) { vantix$carry.finish(); }

    @Inject(method = "close", at = @At("HEAD"))
    private void vantix$end(CallbackInfo ci) { vantix$carry.finish(); }
}
