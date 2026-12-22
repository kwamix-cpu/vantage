package vantix.mixin.world;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.terrain.Place;

/** A number that is worked out at the corners of a cell and blended in between: a whole cell at once, or a line at a time. */
@Mixin(NoiseChunk.NoiseInterpolator.class)
public abstract class BlendMixin {
    @Shadow @Final private DensityFunction noiseFiller;
    @Shadow private double noise000;
    @Shadow private double noise001;
    @Shadow private double noise100;
    @Shadow private double noise101;
    @Shadow private double noise010;
    @Shadow private double noise011;
    @Shadow private double noise110;
    @Shadow private double noise111;
    @Unique private NoiseChunk vantix$chunk;
    @Unique private Place vantix$place;
    @Unique private double[] vantix$blended;
    @Unique private long vantix$cell, vantix$line;
    @Unique private double vantix$z0, vantix$z1;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$chunk(NoiseChunk chunk, DensityFunction from, CallbackInfo ci) {
        vantix$chunk = chunk;
        vantix$place = ((Place.Holder) chunk).vantix$place();
    }

    @Unique
    private double[] vantix$whole(Place p) {
        double[] to = vantix$blended;
        if (vantix$cell == p.cell && to != null) return to;
        vantix$cell = p.cell;
        int w = p.width, h = p.height;
        if (to == null) vantix$blended = to = new double[w * w * h];
        for (int x = 0; x < w; x++) {
            double fx = (double) x / w;
            double a = noise000 + fx * (noise100 - noise000), b = noise010 + fx * (noise110 - noise010);
            double c = noise001 + fx * (noise101 - noise001), d = noise011 + fx * (noise111 - noise011);
            for (int y = 0; y < h; y++) {
                double fy = (double) y / h;
                double e = a + fy * (b - a), f = c + fy * (d - c);
                int i = ((h - 1 - y) * w + x) * w;
                for (int z = 0; z < w; z++) to[i + z] = e + (double) z / w * (f - e);
            }
        }
        return to;
    }

    /**
     * @author Vantix
     * @reason blended once for the whole cell, or when it's asked for
     */
    @Overwrite
    public double compute(DensityFunction.FunctionContext at) {
        if (at != vantix$chunk) return noiseFiller.compute(at);
        Place p = vantix$place;
        if (!p.started) throw new IllegalStateException("Trying to sample interpolator outside the interpolation loop");
        if (p.filling) {
            Place.Holder c = (Place.Holder) vantix$chunk;
            return vantix$whole(p)[((p.height - 1 - c.vantix$inY()) * p.width + c.vantix$inX()) * p.width + c.vantix$inZ()];
        }
        if (vantix$line != p.line) {
            vantix$line = p.line;
            double x = p.x, y = p.y;
            double a = noise000 + y * (noise010 - noise000), b = noise100 + y * (noise110 - noise100);
            double c = noise001 + y * (noise011 - noise001), d = noise101 + y * (noise111 - noise101);
            vantix$z0 = a + x * (b - a);
            vantix$z1 = c + x * (d - c);
        }
        return vantix$z0 + p.z * (vantix$z1 - vantix$z0);
    }

    /**
     * @author Vantix
     * @reason blended once for the whole cell
     */
    @Overwrite
    public void fillArray(double[] to, DensityFunction.ContextProvider from) {
        Place p = vantix$place;
        if (p.filling && from == vantix$chunk) {
            double[] v = vantix$whole(p);
            System.arraycopy(v, 0, to, 0, v.length);
        } else if (p.filling) {
            from.fillAllDirectly(to, (DensityFunction) this);
        } else {
            noiseFiller.fillArray(to, from);
        }
    }
}
