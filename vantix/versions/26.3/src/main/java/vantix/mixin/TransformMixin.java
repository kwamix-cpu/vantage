package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.DynamicGpuData;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** What every draw tells the graphics card about its place and colour, written straight into its memory in place of number by number. */
@Mixin(DynamicGpuData.Transform.class)
public abstract class TransformMixin {
    /** The size of all four, laid out as the shaders read them. */
    private static final int SIZE = 156;
    @Shadow @Final private Matrix4fc modelView;
    @Shadow @Final private Vector4fc colorModulator;
    @Shadow @Final private Vector3fc modelOffset;
    @Shadow @Final private Matrix4fc textureMatrix;

    @WrapMethod(method = "write")
    private void vantix$write(ByteBuffer to, Operation<Void> slowly) {
        int at = to.position();
        if (!to.isDirect() || to.order() != ByteOrder.nativeOrder() || to.remaining() < SIZE) {
            slowly.call(to);
            return;
        }
        modelView.get(at, to);
        textureMatrix.get(at + 64, to);
        colorModulator.get(at + 128, to);
        modelOffset.get(at + 144, to);
        to.position(at + SIZE);
    }
}
