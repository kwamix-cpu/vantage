package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.feature.GizmoFeatureRenderer;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.Thin;

import java.util.List;

/** See {@link Thin}. */
@Mixin(GizmoFeatureRenderer.class)
public abstract class ThinLinesMixin extends RenderTypeFeatureRenderer<GizmoFeatureRenderer.Submit> {
    @Shadow @Final private PoseStack poseStack;

    @WrapMethod(method = "buildLines")
    private void vantix$lines(List<DrawableGizmoPrimitives.Line> lines, CameraRenderState camera, Matrix4fc view, boolean opaque, Operation<Void> draw) {
        if (lines.isEmpty()) return;
        if (!Thin.still(poseStack.last())) {
            draw.call(lines, camera, view, opaque);
            return;
        }
        VertexConsumer to = getVertexBuilder(opaque ? RenderTypes.lines() : RenderTypes.linesTranslucent());
        for (var line : lines) {
            if (!Thin.line(to, view, camera.pos, line.start(), line.end(), line.color(), line.width())) draw.call(List.of(line), camera, view, opaque);
        }
    }
}
