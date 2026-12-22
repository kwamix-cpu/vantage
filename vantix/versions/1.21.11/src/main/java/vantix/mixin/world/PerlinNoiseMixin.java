package vantix.mixin.world;

import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.terrain.Gradients;

/** Layers that count for nothing are left out beforehand, and so is the sum of how much each one counts. */
@Mixin(PerlinNoise.class)
public abstract class PerlinNoiseMixin {
    @Shadow @Final private ImprovedNoise[] noiseLevels;
    @Shadow @Final private DoubleList amplitudes;
    @Shadow @Final private double lowestFreqValueFactor;
    @Shadow @Final private double lowestFreqInputFactor;
    @Unique private ImprovedNoise[] vantix$layers;
    /** The scale of each layer, how much it counts, and how much of that. */
    @Unique private double[] vantix$scale, vantix$much, vantix$part;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$layers(RandomSource random, Pair<Integer, DoubleList> octaves, boolean newer, CallbackInfo ci) {
        int n = 0;
        for (ImprovedNoise l : noiseLevels) if (l != null) n++;
        vantix$layers = new ImprovedNoise[n];
        vantix$scale = new double[n];
        vantix$much = new double[n];
        vantix$part = new double[n];
        double scale = lowestFreqInputFactor, part = lowestFreqValueFactor;
        for (int i = 0, to = 0; i < noiseLevels.length; i++, scale *= 2, part /= 2) {
            if (noiseLevels[i] == null) continue;
            vantix$layers[to] = noiseLevels[i];
            vantix$scale[to] = scale;
            vantix$much[to] = amplitudes.getDouble(i);
            vantix$part[to++] = part;
        }
    }

    /**
     * @author Vantix
     * @reason only the layers that count
     */
    @Overwrite
    public double getValue(double x, double y, double z, double step, double most, boolean flat) {
        double sum = 0;
        ImprovedNoise[] layers = vantix$layers;
        double[] scale = vantix$scale, much = vantix$much, part = vantix$part;
        for (int i = 0; i < layers.length; i++) {
            double s = scale[i];
            sum += much[i] * layers[i].noise(Gradients.near(x * s), flat ? -layers[i].yo : Gradients.near(y * s), Gradients.near(z * s), step * s, most * s) * part[i];
        }
        return sum;
    }

    /**
     * @author Vantix
     * @reason almost always nothing needs to happen
     */
    @Overwrite
    public static double wrap(double v) { return Gradients.near(v); }
}
