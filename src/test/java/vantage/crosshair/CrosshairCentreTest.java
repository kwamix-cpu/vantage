package vantage.crosshair;

import org.junit.jupiter.api.Test;
import vantage.crosshair.CrosshairShapes.CrosshairShape;

import static org.junit.jupiter.api.Assertions.*;

class CrosshairCentreTest {
    private static int middle(CrosshairShape shape, int thickness, int arms) {
        return Crosshair.middle2(CrosshairShapes.build(shape, 6, 6, 0, thickness, 0, 0, arms, 480, 270).fill(), 0, 480, thickness);
    }

    @Test void theMiddleFollowsTheThickness() {
        assertEquals(960, middle(CrosshairShape.CROSS, 2, CrosshairShapes.ALL_ARMS));
        assertEquals(961, middle(CrosshairShape.CROSS, 3, CrosshairShapes.ALL_ARMS));
        assertEquals(960, middle(CrosshairShape.CIRCLE, 1, CrosshairShapes.ALL_ARMS));
        assertEquals(961, middle(CrosshairShape.CROSS, 3, CrosshairShapes.ARM_LEFT), "a missing arm doesn't move it");
        assertEquals(961, Crosshair.middle2(java.util.List.of(), 0, 480, 1));
    }

    @Test void vanillaSitsOnWholeGuiPixels() {
        assertEquals(2 * 479, Crosshair.vanilla2(480, 2));
        assertEquals(3 * 481, Crosshair.vanilla2(481, 3));
    }
}
