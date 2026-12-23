package vantix.mixin;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionBuffers;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Moving;
import vantix.terrain.Region;
import vantix.terrain.Shelf;
import vantix.terrain.Walls;

import java.util.List;
import java.util.Map;

@Mixin(CompiledSectionMesh.class)
public abstract class SectionMeshMixin implements Region.Kept {
    @Unique private int[][] vantix$groups;
    @Unique private Moving[] vantix$moving;
    @Unique private Walls vantix$walls;
    @Unique private final Shelf.Place[] vantix$corners = new Shelf.Place[ChunkSectionLayer.values().length], vantix$orders = new Shelf.Place[ChunkSectionLayer.values().length];
    @Shadow @Final private Map<ChunkSectionLayer, SectionBuffers> buffers;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$keep(TranslucencyPointOfView from, SectionCompiler.Results results, CallbackInfo ci) {
        var made = (Region.Kept) (Object) results;
        vantix$groups = made.vantix$groups();
        vantix$moving = made.vantix$moving();
        vantix$walls = results.visibilitySet instanceof Walls walls ? walls : null;
    }

    @Override public int[][] vantix$groups() { return vantix$groups; }

    @Override public void vantix$groups(int[][] groups) { vantix$groups = groups; }

    @Override public Walls vantix$walls() { return vantix$walls; }

    @Override public Moving[] vantix$moving() { return vantix$moving; }

    @Override public void vantix$moving(Moving[] moving) { vantix$moving = moving; }

    @Override public Shelf.Place[] vantix$corners() { return vantix$corners; }

    @Override public Shelf.Place[] vantix$orders() { return vantix$orders; }

    @Inject(method = "uploadMeshLayer", at = @At("HEAD"), cancellable = true)
    private void vantix$put(ChunkSectionLayer layer, MeshData data, long section, CallbackInfo ci) {
        if (vantix$groups == null) return;
        ci.cancel();
        int l = layer.ordinal(), x = SectionPos.x(section), y = SectionPos.y(section), z = SectionPos.z(section);
        if (vantix$corners[l] != null) vantix$corners[l].free();
        if (vantix$orders[l] != null) vantix$orders[l].free();
        vantix$orders[l] = null;
        vantix$corners[l] = Shelf.put(x, y, z, false, data.vertexBuffer());
        if (data.indexBuffer() != null) vantix$orders[l] = Shelf.put(x, y, z, true, data.indexBuffer());
        // the game only looks at whether there is something, and how much
        buffers.put(layer, new SectionBuffers(vantix$corners[l].buffer(), vantix$orders[l] == null ? null : vantix$orders[l].buffer(), data.drawState().indexCount(), data.drawState().indexType()));
    }

    @Inject(method = "uploadLayerIndexBuffer", at = @At("HEAD"), cancellable = true)
    private void vantix$order(ChunkSectionLayer layer, ByteBufferBuilder.Result result, long section, CallbackInfo ci) {
        if (vantix$groups == null) return;
        ci.cancel();
        int l = layer.ordinal();
        if (!buffers.containsKey(layer)) return;
        if (vantix$orders[l] != null && vantix$orders[l].write(result.byteBuffer())) return;
        if (vantix$orders[l] != null) vantix$orders[l].free();
        vantix$orders[l] = Shelf.put(SectionPos.x(section), SectionPos.y(section), SectionPos.z(section), true, result.byteBuffer());
        buffers.get(layer).setIndexBuffer(vantix$orders[l].buffer());
    }

    /** The buffers are shared, so only the places in them are given back. */
    @Inject(method = "close", at = @At("HEAD"), cancellable = true)
    private void vantix$free(CallbackInfo ci) {
        if (vantix$groups == null) return;
        ci.cancel();
        for (var all : List.of(vantix$corners, vantix$orders)) for (int l = 0; l < all.length; l++) {
            if (all[l] != null) all[l].free();
            all[l] = null;
        }
        buffers.clear();
    }
}
