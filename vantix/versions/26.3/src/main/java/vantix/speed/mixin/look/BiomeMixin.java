package vantix.speed.mixin.look;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.BiomeCorner;

/** Which biome a block is in, without working out all eight around it. */
@Mixin(BiomeManager.class)
abstract class BiomeMixin {
    @Shadow @Final private BiomeResolver noiseBiomeSource;
    @Shadow @Final private long biomeZoomSeed;

    @WrapMethod(method = "getBiome(III)Lnet/minecraft/core/Holder;")
    private Holder<Biome> vantix$biome(int x, int y, int z, Operation<Holder<Biome>> game) {
        int corner = BiomeCorner.of(biomeZoomSeed, x, y, z);
        return noiseBiomeSource.getNoiseBiome((x - 2 >> 2) + (corner >> 2), (y - 2 >> 2) + (corner >> 1 & 1), (z - 2 >> 2) + (corner & 1));
    }
}
