package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.FarCorners;

/** See {@link FarCorners}. */
@Mixin(MeshData.SortState.class)
public abstract class FaceOrderMixin {
    @Shadow @Final private CompactVectorArray centroids;
    @Shadow @Final private VertexFormat.IndexType indexType;

    @WrapMethod(method = "buildSortedIndexBuffer")
    private ByteBufferBuilder.Result vantix$build(ByteBufferBuilder to, VertexSorting sorting, Operation<ByteBufferBuilder.Result> slowly) {
        int[] order = sorting.sort(centroids);
        FarCorners.write(order, to.reserve(order.length * 6 * indexType.bytes), indexType == VertexFormat.IndexType.SHORT);
        return to.build();
    }
}
