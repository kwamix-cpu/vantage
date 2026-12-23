package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Stream;

import java.nio.ByteBuffer;

/** See {@link Stream}. */
@Mixin(RenderType.class)
public abstract class StreamMixin {
    @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexFormat;uploadImmediateVertexBuffer(Ljava/nio/ByteBuffer;)Lcom/mojang/blaze3d/buffers/GpuBuffer;"))
    private GpuBuffer vantix$corners(VertexFormat format, ByteBuffer data, Operation<GpuBuffer> usual, @Share("corner") LocalIntRef corner) {
        // Shaders tell a face's corners apart by their number, so each piece starts at a whole face.
        int at = Stream.put(data, format.getVertexSize() * 4);
        if (at < 0) return usual.call(format, data);
        corner.set(at * 4);
        return Stream.room();
    }

    @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexFormat;uploadImmediateIndexBuffer(Ljava/nio/ByteBuffer;)Lcom/mojang/blaze3d/buffers/GpuBuffer;"))
    private GpuBuffer vantix$order(VertexFormat format, ByteBuffer data, Operation<GpuBuffer> usual, @Local(argsOnly = true) MeshData mesh, @Share("order") LocalIntRef order) {
        int at = Stream.put(data, mesh.drawState().indexType().bytes);
        if (at < 0) return usual.call(format, data);
        order.set(at);
        return Stream.room();
    }

    @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawIndexed(IIII)V"))
    private void vantix$from(RenderPass pass, int corner, int first, int count, int times, Operation<Void> draw, @Share("corner") LocalIntRef corners, @Share("order") LocalIntRef order) {
        draw.call(pass, corner + corners.get(), first + order.get(), count, times);
    }
}
