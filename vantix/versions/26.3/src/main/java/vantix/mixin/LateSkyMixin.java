package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.LateSky;

/** See {@link LateSky}. */
@Mixin(LevelRenderer.class)
public abstract class LateSkyMixin {
    @WrapMethod(method = "lambda$addSkyPass$0")
    private void vantix$later(GpuBufferSlice fog, SkyRenderState state, Operation<Void> draw) {
        if (!LateSky.keep(state.skybox, () -> draw.call(fog, state))) draw.call(fog, state);
    }

    @Inject(method = "executeSolid", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeSolid(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void vantix$now(CallbackInfo ci, @Local(argsOnly = true) RenderPass pass) {
        if (!LateSky.waiting()) return;
        LateSky.into = pass;
        try {
            LateSky.draw();
        } finally {
            LateSky.into = null;
        }
        RenderSystem.bindDefaultUniforms(pass);
    }
}
