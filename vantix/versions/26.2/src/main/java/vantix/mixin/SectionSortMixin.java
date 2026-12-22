package vantix.mixin;

import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.terrain.Switch;

/** Glass and water are sorted from where the region starts, as that's what their corners are counted from. */
@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class SectionSortMixin {
    @Inject(method = "createVertexSorting", at = @At("HEAD"), cancellable = true)
    private void vantix$fromRegion(SectionPos section, Vec3 camera, CallbackInfoReturnable<VertexSorting> cir) {
        if (Switch.on) cir.setReturnValue(VertexSorting.byDistance((float) (camera.x - (section.minBlockX() & ~127)), (float) (camera.y - (section.minBlockY() & ~127)), (float) (camera.z - (section.minBlockZ() & ~127))));
    }
}
