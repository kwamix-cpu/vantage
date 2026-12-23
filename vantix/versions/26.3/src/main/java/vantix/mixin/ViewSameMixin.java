package vantix.mixin;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import java.util.Arrays;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** How wide the camera sees is sent to the graphics card in every frame, though it hardly ever changes. The same numbers aren't sent twice. */
@Mixin(ProjectionMatrixBuffer.class)
public abstract class ViewSameMixin {
    @Shadow @Final private GpuBufferSlice bufferSlice;

    @Unique private float[] vantix$there, vantix$next;

    @Inject(method = "writeBuffer", at = @At("HEAD"), cancellable = true)
    private void vantix$same(Matrix4f view, CallbackInfoReturnable<GpuBufferSlice> cir) {
        if (vantix$next == null) vantix$next = new float[16];
        view.get(vantix$next);
        if (vantix$there != null && Arrays.equals(vantix$there, vantix$next)) cir.setReturnValue(bufferSlice);
    }

    @Inject(method = "writeBuffer", at = @At("RETURN"))
    private void vantix$sent(Matrix4f view, CallbackInfoReturnable<GpuBufferSlice> cir) {
        float[] sent = vantix$next;
        vantix$next = vantix$there;
        vantix$there = sent;
    }
}
