package vantix.mixin;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.terrain.Chunks;
import vantix.terrain.Region;

/** Called when a new order of the sides of glass and water has got its place in the buffers, and the old one is free. */
@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class SectionOrderMixin {
    @Inject(method = "indexBufferUploadCallback", at = @At("HEAD"))
    private void vantix$moved(CompiledSectionMesh mesh, ChunkSectionLayer layer, boolean sorted, CallbackInfo ci) {
        ((Region.Kept) (Object) mesh).vantix$order(null, 0);
        Chunks.sorted++;
    }
}
