package vantix.mixin.world;

import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import vantix.world.terrain.Gradients;

@Mixin(ImprovedNoise.class)
public abstract class ImprovedNoiseMixin {
    @Shadow @Final private byte[] p;
    @Shadow @Final public double xo;
    @Shadow @Final public double yo;
    @Shadow @Final public double zo;

    /**
     * @author Vantix
     * @reason the same numbers in one go
     */
    @Overwrite
    public double noise(double x, double y, double z, double step, double most) {
        x += xo;
        y += yo;
        z += zo;
        int fx = Gradients.floor(x), fy = Gradients.floor(y), fz = Gradients.floor(z);
        double ry = y - fy, sy = ry;
        if (step != 0) sy = ry - Gradients.floor((most >= 0 && most < ry ? most : ry) / step + 1.0E-7F) * step;
        return Gradients.at(p, fx, fy, fz, x - fx, sy, z - fz, ry);
    }
}
