package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Finding the biome of a place put its seven numbers in a new array each time. The search only reads them, so each thread uses one array. */
@Mixin(targets = "net.minecraft.world.level.biome.Climate$RTree")
public abstract class SearchNumbersMixin {
    @Unique private static final ThreadLocal<long[]> vantix$numbers = ThreadLocal.withInitial(() -> new long[7]);

    @WrapOperation(method = "search", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Climate$TargetPoint;toParameterArray()[J"))
    private long[] vantix$fill(Climate.TargetPoint p, Operation<long[]> make) {
        long[] a = vantix$numbers.get();
        a[0] = p.temperature();
        a[1] = p.humidity();
        a[2] = p.continentalness();
        a[3] = p.erosion();
        a[4] = p.depth();
        a[5] = p.weirdness();
        return a; // the seventh is always 0
    }
}
