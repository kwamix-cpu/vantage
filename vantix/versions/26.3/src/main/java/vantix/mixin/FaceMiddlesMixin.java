package vantix.mixin;

import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.FarCorners;

import java.nio.ByteBuffer;

/** See {@link FarCorners}. */
@Mixin(MeshData.class)
public abstract class FaceMiddlesMixin {
    @Inject(method = "decodeQuadCentroids", at = @At("HEAD"), cancellable = true)
    private static void vantix$middles(ByteBuffer from, int corners, VertexFormat format, CompactVectorArray to, int at, CallbackInfo ci) {
        VertexFormatElement place = format.getElement("Position");
        if (place != null && FarCorners.middles(from, corners, format.getVertexSize(), place.offset(), to, at)) ci.cancel();
    }
}
