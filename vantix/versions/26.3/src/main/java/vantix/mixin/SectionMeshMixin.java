package vantix.mixin;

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

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$keep(TranslucencyPointOfView from, SectionCompiler.Results results, long asked, CallbackInfo ci) {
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
}
