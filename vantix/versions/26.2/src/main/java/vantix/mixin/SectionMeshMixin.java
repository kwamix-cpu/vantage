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
import vantix.terrain.Region;

@Mixin(CompiledSectionMesh.class)
public abstract class SectionMeshMixin implements Region.Kept {
    @Unique private int[][] vantix$groups;
    @Unique private final GpuBuffer[] vantix$buffers = new GpuBuffer[ChunkSectionLayer.values().length];
    @Unique private final int[] vantix$starts = new int[ChunkSectionLayer.values().length];

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$keep(TranslucencyPointOfView from, SectionCompiler.Results results, CallbackInfo ci) { vantix$groups = ((Region.Kept) (Object) results).vantix$groups(); }

    @Override public int[][] vantix$groups() { return vantix$groups; }

    @Override public void vantix$groups(int[][] groups) { vantix$groups = groups; }

    @Override public GpuBuffer[] vantix$buffers() { return vantix$buffers; }

    @Override public int[] vantix$starts() { return vantix$starts; }
}
