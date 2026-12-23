package vantix.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Slots;

import java.nio.ByteBuffer;

/** How the world is put on the screen changes with every step, and then goes to a new place, see {@link Slots}. Standing still it stays the same, and isn't sent again. */
@Mixin(ProjectionMatrixBuffer.class)
public abstract class ViewSlotsMixin {
    @Unique private @Nullable Slots vantix$slots;
    @Unique private @Nullable GpuBufferSlice vantix$now, vantix$last;
    @Unique private final Matrix4f vantix$sent = new Matrix4f();

    @WrapOperation(method = "writeBuffer", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;writeToBuffer(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Ljava/nio/ByteBuffer;)V"))
    private void vantix$write(CommandEncoder encoder, GpuBufferSlice to, ByteBuffer data, Operation<Void> write) {
        if (vantix$slots == null) vantix$slots = new Slots("Vantix view", RenderSystem.PROJECTION_MATRIX_UBO_SIZE);
        GpuBuffer written = vantix$slots.write(data);
        vantix$now = written == null ? null : written.slice();
        if (written == null) write.call(encoder, to, data);
    }

    @WrapMethod(method = "writeBuffer")
    private GpuBufferSlice vantix$same(Matrix4f view, Operation<GpuBufferSlice> send) {
        if (vantix$last != null && view.equals(vantix$sent)) return vantix$last;
        GpuBufferSlice usual = send.call(view);
        vantix$sent.set(view);
        return vantix$last = vantix$now != null ? vantix$now : usual;
    }

    /** The game doesn't get as far as sending when it knows by itself that nothing changed, and then gives its own place. */
    @ModifyReturnValue(method = "getBuffer(Lnet/minecraft/client/renderer/Projection;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;", at = @At("RETURN"))
    private GpuBufferSlice vantix$use(GpuBufferSlice usual) { return vantix$last != null ? vantix$last : usual; }

    @Inject(method = "close", at = @At("RETURN"))
    private void vantix$close(CallbackInfo ci) {
        vantix$now = vantix$last = null;
        if (vantix$slots != null) vantix$slots.close();
    }
}
