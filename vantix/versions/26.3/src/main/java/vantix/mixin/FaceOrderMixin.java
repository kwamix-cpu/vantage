package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.pipeline.IndexType;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.FarCorners;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** See {@link FarCorners}. */
@Mixin(MeshData.SortState.class)
public abstract class FaceOrderMixin {
    @Shadow @Final private CompactVectorArray centroids;
    @Shadow @Final private IndexType indexType;

    @WrapMethod(method = "buildSortedIndexBuffer")
    private ByteBufferBuilder.Result vantix$build(ByteBufferBuilder to, VertexSorting sorting, Operation<ByteBufferBuilder.Result> slowly) {
        int[] order = sorting.sort(centroids);
        FarCorners.write(order, to.reserve(order.length * 6 * indexType.bytes), indexType == IndexType.SHORT);
        return to.build();
    }

    @WrapMethod(method = "writeSortedIndexBuffer")
    private void vantix$write(ByteBuffer to, VertexSorting sorting, Operation<Void> slowly) {
        int bytes = centroids.size() * 6 * indexType.bytes;
        if (!to.isDirect() || to.order() != ByteOrder.nativeOrder() || to.remaining() < bytes) {
            slowly.call(to, sorting);
            return;
        }
        FarCorners.write(sorting.sort(centroids), MemoryUtil.memAddress(to), indexType == IndexType.SHORT);
        to.position(to.position() + bytes);
    }
}
