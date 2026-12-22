package vantix.mixin;

import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.terrain.Chunks;

@Mixin(ChunkSectionsToRender.class)
public abstract class ChunkDrawMixin implements Chunks.Carrier {
    @Unique private Chunks vantix$chunks;

    @Override public void vantix$chunks(Chunks chunks) { vantix$chunks = chunks; }

    @Inject(method = "renderGroup", at = @At("HEAD"), cancellable = true)
    private void vantix$draw(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo ci) {
        if (vantix$chunks == null) return;
        vantix$chunks.draw((ChunkSectionsToRender) (Object) this, group, sampler);
        ci.cancel();
    }
}
