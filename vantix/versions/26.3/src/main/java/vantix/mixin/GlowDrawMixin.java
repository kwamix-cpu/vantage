package vantix.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Glow;
import vantix.draw.GlowDraw;

/** What may glow is measured while its corners are still at hand. */
@Mixin(StagedVertexBuffer.Draw.class)
public abstract class GlowDrawMixin implements GlowDraw {
    @Unique private float @Nullable [] vantix$box;
    @Unique private @Nullable Matrix4f vantix$view;

    @Inject(method = "append", at = @At("HEAD"))
    private void vantix$measure(MeshData mesh, CallbackInfo ci) {
        if (Glow.measurable(mesh)) vantix$box = Glow.measure(mesh, vantix$box);
    }

    @Override public void vantix$from() { vantix$view = new Matrix4f(RenderSystem.getModelViewMatrixCopy()); }

    @Override public void vantix$glows() { Glow.add(vantix$box, vantix$view); }
}
