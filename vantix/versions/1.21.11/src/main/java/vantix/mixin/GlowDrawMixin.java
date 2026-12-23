package vantix.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Glow;

/** What glows is measured when it's drawn. */
@Mixin(RenderType.class)
public abstract class GlowDrawMixin {
    @Shadow @Final private RenderSetup state;

    @Inject(method = "draw", at = @At("HEAD"))
    private void vantix$glows(MeshData mesh, CallbackInfo ci) {
        if (state.outputTarget != OutputTarget.OUTLINE_TARGET) return;
        boolean usual = (state.pipeline == RenderPipelines.OUTLINE_CULL || state.pipeline == RenderPipelines.OUTLINE_NO_CULL) && Glow.measurable(mesh);
        Glow.add(usual ? Glow.measure(mesh, null) : null, RenderSystem.getModelViewMatrix());
    }
}
