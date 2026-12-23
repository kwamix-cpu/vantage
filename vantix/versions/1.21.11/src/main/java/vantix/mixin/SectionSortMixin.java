package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.terrain.Switch;

/** Glass and water are sorted from where the region starts, as that's what their corners are counted from. */
@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class SectionSortMixin {
    @WrapOperation(method = "createVertexSorting", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexSorting;byDistance(FFF)Lcom/mojang/blaze3d/vertex/VertexSorting;"))
    private VertexSorting vantix$fromRegion(float x, float y, float z, Operation<VertexSorting> old, SectionPos section) {
        return Switch.on ? old.call(x + (section.minBlockX() & 127), y + (section.minBlockY() & 127), z + (section.minBlockZ() & 127)) : old.call(x, y, z);
    }
}
