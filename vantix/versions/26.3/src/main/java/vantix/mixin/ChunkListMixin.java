package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.renderer.DynamicGpuData.IndexedDraw;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.terrain.Chunks;
import vantix.terrain.Switch;

import java.util.List;

/** Only the sections that can be seen are drawn, and of those only the sides that can face the camera. */
@Mixin(LevelRenderer.class)
public abstract class ChunkListMixin {
    @Shadow @Final private LevelRenderState levelRenderState;

    @WrapOperation(method = "extractSectionDrawGroups", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"))
    private ObjectListIterator<SectionRenderDispatcher.RenderSection> vantix$inSight(ObjectArrayList<SectionRenderDispatcher.RenderSection> all, Operation<ObjectListIterator<SectionRenderDispatcher.RenderSection>> then) {
        return then.call(Switch.on ? Chunks.inSight(all, levelRenderState.cameraRenderState) : all);
    }

    @WrapOperation(method = "extractSectionDrawGroups", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 2))
    private boolean vantix$facing(List<Object> to, Object draw, Operation<Boolean> then, @Local SectionRenderDispatcher.RenderSection section, @Local SectionMesh mesh, @Local ChunkSectionLayer layer) {
        return Switch.on && Chunks.facing(to, (IndexedDraw) draw, section, mesh, layer, levelRenderState.cameraRenderState) || then.call(to, draw);
    }
}
