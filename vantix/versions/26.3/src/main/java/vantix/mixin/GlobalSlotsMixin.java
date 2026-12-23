package vantix.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Slots;

import java.nio.ByteBuffer;

/** The numbers all shaders share change every picture. See {@link Slots}. */
@Mixin(GlobalSettingsUniform.class)
public abstract class GlobalSlotsMixin {
    @Unique private final Slots vantix$slots = new Slots("Vantix globals", GlobalSettingsUniform.UBO_SIZE);
    @Unique private @Nullable GpuBuffer vantix$now;

    @WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;writeToBuffer(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Ljava/nio/ByteBuffer;)V"))
    private void vantix$write(CommandEncoder encoder, GpuBufferSlice to, ByteBuffer data, Operation<Void> write) {
        vantix$now = vantix$slots.write(data);
        if (vantix$now == null) write.call(encoder, to, data);
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setGlobalSettingsUniform(Lcom/mojang/renderpearl/api/buffers/GpuBuffer;)V"))
    private GpuBuffer vantix$use(GpuBuffer usual) { return vantix$now != null ? vantix$now : usual; }

    @Inject(method = "close", at = @At("RETURN"))
    private void vantix$close(CallbackInfo ci) { vantix$slots.close(); }
}
