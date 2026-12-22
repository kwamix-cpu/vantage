package vantix.mixin.world;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.synth.GradientNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import vantix.world.terrain.PerlinVolume;

/** The same noise, with the parts that repeat worked out once. */
@Mixin(PerlinNoise.class)
abstract class PerlinNoiseMixin extends GradientNoise {
    private PerlinNoiseMixin(RandomSource random) { super(random); }

    /**
     * @author KwamiX
     * @reason nearly every number was worked out again for each column
     */
    @Overwrite
    @Override
    public void addToVolume(DensityBuffer buffer, DensityVolume volume, double xzScale, double yScale, float amplitude) {
        PerlinVolume.Line x = new PerlinVolume.Line(volume.sizeX()), y = new PerlinVolume.Line(volume.sizeY()), z = new PerlinVolume.Line(volume.sizeZ());
        for (int i = 0; i < volume.sizeX(); i++) vantix$place(x, i, wrap(volume.blockX(i) * xzScale) + offsetX);
        for (int i = 0; i < volume.sizeY(); i++) vantix$place(y, i, wrap(volume.blockY(i) * yScale) + offsetY);
        for (int i = 0; i < volume.sizeZ(); i++) vantix$place(z, i, wrap(volume.blockZ(i) * xzScale) + offsetZ);
        PerlinVolume.add(buffer, volume, perms, x, y, z, amplitude);
    }

    private static void vantix$place(PerlinVolume.Line line, int i, double at) {
        int floor = Mth.floor(at);
        float near = (float) (at - floor);
        line.set(i, floor, near, near);
    }
}
