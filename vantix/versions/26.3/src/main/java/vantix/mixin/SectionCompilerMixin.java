package vantix.mixin;

import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.terrain.Builder;

/** Chunks are built by Vantix, when Sodium isn't there to do it. */
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    @Shadow @Final private boolean ambientOcclusion, cutoutLeaves;
    @Shadow @Final private BlockStateModelSet blockModelSet;
    @Shadow @Final private FluidStateModelSet fluidModelSet;
    @Shadow @Final private BlockColors blockColors;

    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void vantix$build(SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack memory, CallbackInfoReturnable<SectionCompiler.Results> cir) {
        if (vantix.terrain.Switch.on) cir.setReturnValue(Builder.build(section, region, sorting, memory, ambientOcclusion, cutoutLeaves, blockModelSet, fluidModelSet, blockColors));
    }
}
