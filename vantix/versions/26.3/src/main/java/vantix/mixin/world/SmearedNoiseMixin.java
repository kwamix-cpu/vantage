package vantix.mixin.world;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import net.minecraft.world.level.levelgen.synth.SmearedPerlinNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import vantix.world.terrain.PerlinVolume;

/** The same noise, with the parts that repeat worked out once. */
@Mixin(SmearedPerlinNoise.class)
abstract class SmearedNoiseMixin extends PerlinNoise {
    private SmearedNoiseMixin(RandomSource random) { super(random); }

    @Shadow private double computeFudgeY(double originalY, double relativeY) { throw new AssertionError(); }

    /**
     * @author KwamiX
     * @reason nearly every number was worked out again for each column
     */
    @Overwrite
    @Override
    public void addToVolume(DensityBuffer buffer, DensityVolume volume, double xzScale, double yScale, float amplitude) {
        PerlinVolume.Line x = new PerlinVolume.Line(volume.sizeX()), y = new PerlinVolume.Line(volume.sizeY()), z = new PerlinVolume.Line(volume.sizeZ());
        for (int i = 0; i < volume.sizeX(); i++) vantix$place(x, i, wrap(volume.blockX(i) * xzScale) + offsetX);
        for (int i = 0; i < volume.sizeZ(); i++) vantix$place(z, i, wrap(volume.blockZ(i) * xzScale) + offsetZ);
        for (int i = 0; i < volume.sizeY(); i++) {
            double from = volume.blockY(i) * yScale, at = wrap(from) + offsetY;
            int floor = Mth.floor(at);
            double near = at - floor;
            y.set(i, floor, (float) (near - computeFudgeY(from, near)), (float) near);
        }
        PerlinVolume.add(buffer, volume, perms, x, y, z, amplitude);
    }

    private static void vantix$place(PerlinVolume.Line line, int i, double at) {
        int floor = Mth.floor(at);
        float near = (float) (at - floor);
        line.set(i, floor, near, near);
    }
}
