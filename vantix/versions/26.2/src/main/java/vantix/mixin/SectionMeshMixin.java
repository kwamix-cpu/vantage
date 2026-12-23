package vantix.mixin;

import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Moving;
import vantix.terrain.Region;
import vantix.terrain.Walls;

@Mixin(CompiledSectionMesh.class)
public abstract class SectionMeshMixin implements Region.Kept {
    @Unique private int[][] vantix$groups;
    @Unique private Moving[] vantix$moving;
    @Unique private Walls vantix$walls;
    @Unique private final GpuBuffer[] vantix$buffers = new GpuBuffer[ChunkSectionLayer.values().length];
    @Unique private final int[] vantix$starts = new int[ChunkSectionLayer.values().length];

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

    @Override public GpuBuffer[] vantix$buffers() { return vantix$buffers; }

    @Override public int[] vantix$starts() { return vantix$starts; }

    @Unique private GpuBuffer vantix$order;
    @Unique private long vantix$orderAt;

    @Override public GpuBuffer vantix$order() { return vantix$order; }

    @Override public long vantix$orderAt() { return vantix$orderAt; }

    @Override public void vantix$order(GpuBuffer order, long at) {
        vantix$order = order;
        vantix$orderAt = at;
    }
}
