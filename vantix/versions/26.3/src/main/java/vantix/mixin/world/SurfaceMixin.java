package vantix.mixin.world;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.material.MaterialSystem;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.terrain.SurfacePlans;

import java.util.Set;

/** The surface of the land is made with shorter rules for each biome. */
@Mixin(MaterialSystem.class)
abstract class SurfaceMixin {
    @Unique private volatile SurfacePlans vantix$plans;

    @Inject(method = "buildSurface", at = @At("HEAD"), cancellable = true)
    private void vantix$build(RandomState random, BiomeManager biomes, WorldGenerationContext world, ChunkAccess chunk, NoiseChunk noise, MaterialRule source, Set<Holder<Biome>> possible, CallbackInfo ci) {
        SurfacePlans plans = vantix$plans, now = SurfacePlans.of(plans, source, world);
        if (now != plans) vantix$plans = now;
        now.build((MaterialSystem) (Object) this, random, biomes, world, chunk, noise, possible);
        ci.cancel();
    }
}
