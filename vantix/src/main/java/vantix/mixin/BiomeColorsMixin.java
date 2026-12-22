package vantix.mixin;

import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.DryFoliageColor;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.GrassColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.config.Looks;

/** The same grass, leaves and water in every biome, with nothing to look up or blend. */
@Mixin(BiomeColors.class)
public abstract class BiomeColorsMixin {
    @Inject(method = "getAverageGrassColor", at = @At("HEAD"), cancellable = true)
    private static void vantix$grass(CallbackInfoReturnable<Integer> cir) { if (!Looks.Sky.BIOME_COLORS.on()) cir.setReturnValue(GrassColor.getDefaultColor()); }

    @Inject(method = "getAverageFoliageColor", at = @At("HEAD"), cancellable = true)
    private static void vantix$leaves(CallbackInfoReturnable<Integer> cir) { if (!Looks.Sky.BIOME_COLORS.on()) cir.setReturnValue(FoliageColor.FOLIAGE_DEFAULT); }

    @Inject(method = "getAverageDryFoliageColor", at = @At("HEAD"), cancellable = true)
    private static void vantix$dry(CallbackInfoReturnable<Integer> cir) { if (!Looks.Sky.BIOME_COLORS.on()) cir.setReturnValue(DryFoliageColor.FOLIAGE_DRY_DEFAULT); }

    @Inject(method = "getAverageWaterColor", at = @At("HEAD"), cancellable = true)
    private static void vantix$water(CallbackInfoReturnable<Integer> cir) { if (!Looks.Sky.BIOME_COLORS.on()) cir.setReturnValue(0xFF3F76E4); }
}
