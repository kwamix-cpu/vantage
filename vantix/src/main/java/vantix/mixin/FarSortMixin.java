package vantix.mixin;

import com.mojang.blaze3d.vertex.VertexSorting;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.FarCorners;
import vantix.draw.FarFirst;

/** See-through faces are sorted as plain numbers, without asking for each pair which one is nearer. */
@Mixin(VertexSorting.class)
public interface FarSortMixin {
    @Inject(method = "byDistance(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/vertex/VertexSorting;", at = @At("HEAD"), cancellable = true)
    private static void vantix$point(Vector3fc from, CallbackInfoReturnable<VertexSorting> cir) { cir.setReturnValue(points -> FarCorners.order(points, from)); }

    @Inject(method = "byDistance(Lcom/mojang/blaze3d/vertex/VertexSorting$DistanceFunction;)Lcom/mojang/blaze3d/vertex/VertexSorting;", at = @At("HEAD"), cancellable = true)
    private static void vantix$any(VertexSorting.DistanceFunction far, CallbackInfoReturnable<VertexSorting> cir) {
        cir.setReturnValue(points -> {
            Vector3f p = new Vector3f();
            return FarFirst.order(points.size(), i -> far.apply(points.get(i, p)));
        });
    }
}
