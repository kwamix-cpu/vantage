package vantix.speed.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Ease;

@Mixin(targets = "net.minecraft.world.level.NaturalSpawner$SpawnState")
abstract class MobCapMixin {
    @ModifyExpressionValue(method = "canSpawnForCategoryGlobal", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/MobCategory;getMaxInstancesPerChunk()I"))
    private int vantix$fewer(int most) { return Ease.mobs(most); }
}
