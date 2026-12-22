package vantix.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureManager;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.terrain.Chunks;
import vantix.terrain.Switch;

@Mixin(LevelRenderer.class)
public abstract class ChunkPrepareMixin {
    @Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
    @Shadow @Final private TextureManager textureManager;
    @Shadow @Final private LevelRenderState levelRenderState;
    @Shadow private @Nullable SectionRenderDispatcher sectionRenderDispatcher;
    @Unique private final Chunks vantix$chunks = new Chunks();

    @Inject(method = "prepareChunkRenders", at = @At("HEAD"), cancellable = true)
    private void vantix$prepare(Matrix4fc view, CallbackInfoReturnable<ChunkSectionsToRender> cir) {
        if (Switch.on && sectionRenderDispatcher != null) cir.setReturnValue(vantix$chunks.prepare(visibleSections, sectionRenderDispatcher, textureManager, view, levelRenderState.cameraRenderState));
    }
}
