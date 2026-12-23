package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.FeatureRendererMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.Vantix;
import vantix.draw.Carry;

/** When a mod fails in the middle of a frame and the game carries on, the half drawn frame would make every later one fail too. It's cleared first here. */
@Mixin(FeatureRenderDispatcher.class)
public abstract class FrameLeftMixin {
    @Shadow @Final private FeatureRenderDispatcher.PreparedFrame preparedFrame;
    @Shadow @Final private StagedVertexBuffer stagedVertexBuffer;
    @Shadow @Final private FeatureRendererMap featureRenderers;

    /** Set while a frame is being prepared. */
    @Unique private boolean vantix$half;

    @WrapMethod(method = "prepareFrameWithContext")
    private FeatureRenderDispatcher.PreparedFrame vantix$whole(FeatureFrameContext frame, SubmitNodeStorage things, Operation<FeatureRenderDispatcher.PreparedFrame> prepare) {
        if (vantix$half || preparedFrame.context != null) vantix$clear(frame);
        vantix$half = true;
        FeatureRenderDispatcher.PreparedFrame made = prepare.call(frame, things);
        vantix$half = false;
        return made;
    }

    @Unique private void vantix$clear(FeatureFrameContext frame) {
        Vantix.LOG.warn("A frame wasn't finished because of an error, so what's left of it is cleared");
        for (var part : featureRenderers.values()) {
            try {
                part.finishExecute(frame);
            } catch (RuntimeException e) {
                Vantix.LOG.warn("Couldn't clear {}", part, e);
            }
        }
        StagedVertexBuffer corners = stagedVertexBuffer;
        if (corners.lastVertexBuilder != null) {
            corners.lastVertexBuilder = null;
            corners.lastBuildingDraw = null;
            ByteBufferBuilder.Result half = corners.stagingBuffer.build();
            if (half != null) half.close();
        }
        Carry.finishAll();
        corners.endDraw();
        corners.stagingBuffer.discard();
        preparedFrame.context = null;
        preparedFrame.submitNodeStorage = null;
        preparedFrame.allSubmits.clear();
        preparedFrame.groupsByPhase.clear();
        preparedFrame.groupsByFeature.clear();
    }
}
