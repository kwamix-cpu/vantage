package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.BlockMarker;
import net.minecraft.client.particle.BreakingItemParticle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Soft;

/** Crumbs of solid blocks and items are drawn as solid particles. */
@Mixin({TerrainParticle.class, BreakingItemParticle.class, BlockMarker.class})
public abstract class SolidCrumbsMixin extends SingleQuadParticle {
    @Unique private static final Layer vantix$blocks = new Layer(false, TextureAtlas.LOCATION_BLOCKS, RenderPipelines.OPAQUE_PARTICLE);
    @Unique private static final Layer vantix$items = new Layer(false, TextureAtlas.LOCATION_ITEMS, RenderPipelines.OPAQUE_PARTICLE);

    protected SolidCrumbsMixin(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) { super(level, x, y, z, sprite); }

    @ModifyReturnValue(method = "getLayer", at = @At("RETURN"))
    private Layer vantix$solid(Layer layer) {
        if (alpha < 1 || layer != Layer.TERRAIN && layer != Layer.ITEMS || Soft.is(sprite)) return layer;
        return layer == Layer.TERRAIN ? vantix$blocks : vantix$items;
    }
}
