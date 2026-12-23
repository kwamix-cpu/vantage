package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.LateSky;

/** See {@link LateSky}. */
@Mixin(LevelRenderer.class)
public abstract class LateSkyMixin {
    @WrapMethod(method = "method_62215")
    private static void vantix$later(GpuBufferSlice fog, SkyRenderState state, SkyRenderer sky, Operation<Void> draw) {
        if (!LateSky.keep(state.skybox, () -> draw.call(fog, state, sky))) draw.call(fog, state, sky);
    }

    @Inject(method = "method_62214", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/blaze3d/textures/GpuSampler;)V", ordinal = 0, shift = At.Shift.AFTER))
    private void vantix$now(CallbackInfo ci) { LateSky.draw(); }
}
