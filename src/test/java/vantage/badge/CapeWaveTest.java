package vantage.badge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Capes that wave: how far each part leans. */
class CapeWaveTest {
    @Test void itStaysOffTheBack() {
        for (float hang : new float[]{0, 6, 27, 48, 113, 200}) for (int t = 0; t < 400; t++)
            for (float a : CapeWave.leans(hang, t)) assertTrue(a >= 3 && a <= 165, hang + " at " + t);
    }

    @Test void itHangsStandingStillAndLiftsAtARun() {
        assertTrue(mean(6) < 25, "" + mean(6));
        assertTrue(mean(48) > 45, "" + mean(48));
        assertTrue(mean(113) > mean(48) + 40, "higher still while falling");
    }

    @Test void itNeverJumps() {
        for (float hang = 0; hang < 150; hang += 0.5f) for (int t = 0; t < 40; t++) {
            float[] a = CapeWave.leans(hang, t), b = CapeWave.leans(hang + 0.5f, t), c = CapeWave.leans(hang, t + 0.05f);
            for (int i = 0; i < a.length; i++) assertTrue(Math.abs(a[i] - b[i]) < 2 && Math.abs(a[i] - c[i]) < 3, hang + " at " + t);
        }
    }

    private static double mean(float hang) {
        double sum = 0;
        for (int t = 0; t < 400; t++) for (float a : CapeWave.leans(hang, t)) sum += a;
        return sum / 400 / (CapeWave.PIECES + 1);
    }
}
