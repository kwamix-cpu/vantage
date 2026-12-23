package vantix.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nearly all particles are turned the same way, towards you. The game turns all four corners of each; here one turn does for all in a row. */
@Mixin(QuadParticleRenderState.class)
public abstract class QuadCornersMixin {
    @Unique private float vantix$x, vantix$y, vantix$z, vantix$w = Float.NaN;
    /** Where right and up are for that turn. */
    @Unique private float vantix$rx, vantix$ry, vantix$rz, vantix$ux, vantix$uy, vantix$uz;

    @Inject(method = "renderRotatedQuad", at = @At("HEAD"), cancellable = true)
    private void vantix$corners(VertexConsumer to, float x, float y, float z, float qx, float qy, float qz, float qw, float size, float u0, float u1, float v0, float v1, int color, int light, CallbackInfo ci) {
        if (qx != vantix$x || qy != vantix$y || qz != vantix$z || qw != vantix$w) {
            vantix$x = qx;
            vantix$y = qy;
            vantix$z = qz;
            vantix$w = qw;
            vantix$rx = 1 - 2 * (qy * qy + qz * qz);
            vantix$ry = 2 * (qx * qy + qz * qw);
            vantix$rz = 2 * (qx * qz - qy * qw);
            vantix$ux = 2 * (qx * qy - qz * qw);
            vantix$uy = 1 - 2 * (qx * qx + qz * qz);
            vantix$uz = 2 * (qy * qz + qx * qw);
        }
        float rx = vantix$rx * size, ry = vantix$ry * size, rz = vantix$rz * size, ux = vantix$ux * size, uy = vantix$uy * size, uz = vantix$uz * size;
        to.addVertex(x + rx - ux, y + ry - uy, z + rz - uz).setUv(u1, v1).setColor(color).setLight(light);
        to.addVertex(x + rx + ux, y + ry + uy, z + rz + uz).setUv(u1, v0).setColor(color).setLight(light);
        to.addVertex(x - rx + ux, y - ry + uy, z - rz + uz).setUv(u0, v0).setColor(color).setLight(light);
        to.addVertex(x - rx - ux, y - ry - uy, z - rz - uz).setUv(u0, v1).setColor(color).setLight(light);
        ci.cancel();
    }
}
