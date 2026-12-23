package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Bedrock and deepslate thin out by chance. The game made a random generator for every block there and drew one number; the number alone is worked out here. */
@Mixin(targets = "net.minecraft.world.level.levelgen.SurfaceRules$VerticalGradientConditionSource$1VerticalGradientCondition")
public abstract class GradientMixin {
    /** Stands for a generator that only its first number is wanted from. */
    @Unique private static final RandomSource vantix$first = new XoroshiroRandomSource(0, 0);
    @Unique private float vantix$number;

    @WrapOperation(method = "compute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/PositionalRandomFactory;at(III)Lnet/minecraft/util/RandomSource;"))
    private RandomSource vantix$at(PositionalRandomFactory all, int x, int y, int z, Operation<RandomSource> make) {
        if (!(all instanceof XoroshiroRandomSource.XoroshiroPositionalRandomFactory f)) return make.call(all, x, y, z);
        long low = Mth.getSeed(x, y, z) ^ f.seedLo, high = f.seedHi;
        if ((low | high) == 0) { // the generator can't start from nothing
            low = 0x9E3779B97F4A7C15L;
            high = 0x6A09E667F3BCC909L;
        }
        vantix$number = (Long.rotateLeft(low + high, 17) + low >>> 40) * 0x1p-24F;
        return vantix$first;
    }

    @WrapOperation(method = "compute", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F"))
    private float vantix$draw(RandomSource from, Operation<Float> next) { return from == vantix$first ? vantix$number : next.call(from); }
}
