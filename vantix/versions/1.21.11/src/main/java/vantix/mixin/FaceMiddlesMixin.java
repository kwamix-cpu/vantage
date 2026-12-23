package vantix.mixin;

import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.FarCorners;

import java.nio.ByteBuffer;

/** See {@link FarCorners}. */
@Mixin(MeshData.class)
public abstract class FaceMiddlesMixin {
    @Inject(method = "unpackQuadCentroids", at = @At("HEAD"), cancellable = true)
    private static void vantix$middles(ByteBuffer from, int corners, VertexFormat format, CallbackInfoReturnable<CompactVectorArray> cir) {
        int offset = format.getOffset(VertexFormatElement.POSITION);
        if (offset < 0) return;
        CompactVectorArray to = new CompactVectorArray(corners / 4);
        if (FarCorners.middles(from, corners, format.getVertexSize(), offset, to, 0)) cir.setReturnValue(to);
    }
}
