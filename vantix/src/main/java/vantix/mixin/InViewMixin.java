package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.FrustumIntersection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** For mobs and particles the game only needs "in view or not", but worked out whether every corner is in view too. */
@Mixin(Frustum.class)
public abstract class InViewMixin {
    @Shadow @Final private FrustumIntersection intersection;
    @Shadow private double camX;
    @Shadow private double camY;
    @Shadow private double camZ;

    @WrapOperation(method = "isVisible", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/culling/Frustum;cubeInFrustum(DDDDDD)I"))
    private int vantix$seen(Frustum self, double x0, double y0, double z0, double x1, double y1, double z1, Operation<Integer> corners) {
        return intersection.testAab((float) (x0 - camX), (float) (y0 - camY), (float) (z0 - camZ), (float) (x1 - camX), (float) (y1 - camY), (float) (z1 - camZ))
                ? FrustumIntersection.INTERSECT : FrustumIntersection.OUTSIDE;
    }
}
