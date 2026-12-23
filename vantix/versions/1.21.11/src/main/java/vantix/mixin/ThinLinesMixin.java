package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.Thin;

import java.util.List;

/** See {@link Thin}. */
@Mixin(DrawableGizmoPrimitives.Group.class)
public abstract class ThinLinesMixin {
    @Shadow @Final private boolean opaque;
    @Shadow @Final @Mutable private List<DrawableGizmoPrimitives.Line> lines;

    @WrapMethod(method = "renderLines")
    private void vantix$lines(PoseStack poses, MultiBufferSource buffers, CameraRenderState camera, Matrix4f view, Operation<Void> draw) {
        if (lines.isEmpty()) return;
        if (!Thin.still(poses.last())) {
            draw.call(poses, buffers, camera, view);
            return;
        }
        VertexConsumer to = buffers.getBuffer(opaque ? RenderTypes.lines() : RenderTypes.linesTranslucent());
        List<DrawableGizmoPrimitives.Line> all = lines;
        for (var line : all) {
            if (Thin.line(to, view, camera.pos, line.start(), line.end(), line.color(), line.width())) continue;
            lines = List.of(line);
            draw.call(poses, buffers, camera, view);
            lines = all;
        }
    }
}
