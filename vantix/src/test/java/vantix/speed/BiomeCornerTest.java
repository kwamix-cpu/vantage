package vantix.speed;

import net.minecraft.world.level.biome.BiomeManager;
import org.junit.jupiter.api.Test;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BiomeCornerTest {
    /** The same corner as the game finds, which works out all eight. */
    @Test void sameAsTheGame() throws Throwable {
        Method m = BiomeManager.class.getDeclaredMethod("getFiddledDistance", long.class, int.class, int.class, int.class, double.class, double.class, double.class);
        m.setAccessible(true);
        MethodHandle distance = MethodHandles.lookup().unreflect(m);
        Random r = new Random(1);
        for (int i = 0; i < 2_000_000; i++) {
            long seed = r.nextLong();
            int spread = 1 << 1 + r.nextInt(25), x = r.nextInt(spread) - spread / 2, y = r.nextInt(400) - 70, z = r.nextInt(spread) - spread / 2;
            int ax = x - 2, ay = y - 2, az = z - 2, best = 0;
            double near = Double.POSITIVE_INFINITY;
            for (int c = 0; c < 8; c++) {
                int nx = c >> 2, ny = c >> 1 & 1, nz = c & 1;
                double d = (double) distance.invokeExact(seed, (ax >> 2) + nx, (ay >> 2) + ny, (az >> 2) + nz,
                        (ax & 3) / 4.0 - nx, (ay & 3) / 4.0 - ny, (az & 3) / 4.0 - nz);
                if (near > d) {
                    near = d;
                    best = c;
                }
            }
            assertEquals(best, BiomeCorner.of(seed, x, y, z), () -> seed + " at " + x + " " + y + " " + z);
        }
    }
}
