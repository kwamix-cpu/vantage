package vantage.tweaks;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TweaksMathTest {
    @Test void zoomMakesThingsThatManyTimesBigger() {
        float f = Zoom.narrowed(90, 4);
        assertEquals(4, Math.tan(Math.toRadians(45)) / Math.tan(Math.toRadians(f / 2)), 1e-3);
        assertEquals(2, Zoom.between(1, 4, 0.5f), 1e-5);
        for (int style = 0; style < 4; style++) {
            assertEquals(0, Zoom.ease(0, style), 1e-6);
            assertEquals(1, Zoom.ease(1, style), 1e-6);
        }
    }

    @Test void blendKeepsItsStrengthEveryFrame() {
        assertEquals(0.5f, MotionBlur.share(50, false), 1e-6);
        assertTrue(MotionBlur.share(50, true) > 0.8f);
        assertTrue(MotionBlur.share(100, true) < 1);   // the old picture always fades
    }

    @Test void evenAlwaysBlendsAndAlwaysHoldsEnoughFrames() {
        assertEquals(5, MotionBlur.frames(1000f / 300, 50), 1e-3);
        assertEquals(2, MotionBlur.frames(1000f / 30, 50), 1e-3);   // still a blur at 30 FPS
        for (float n = 1; n < 40; n += 0.3f) assertTrue(3 * MotionBlur.size(n) + 1 >= n);
    }

    @Test void smoothBlurIsItsStrengthAt180Frames() {
        float at180 = 1000f / 180;
        assertEquals(0.5f, MotionBlur.blend(at180, 50, false), 1e-4);
        assertEquals(0.5f, Math.pow(MotionBlur.blend(at180 / 4, 50, false), 4), 1e-4);
        assertEquals(0.5f, MotionBlur.blend(at180 * 2.5f, 50, true), 1e-4);
        assertTrue(MotionBlur.blend(1, 100, true) < 1);   // the old picture always fades
    }

    @Test void turningRightMovesThePictureLeft() {
        // looking along -z, then a little to the right (a negative turn around up)
        org.joml.Quaternionf from = new org.joml.Quaternionf(), to = new org.joml.Quaternionf().rotateY(-0.1f);
        org.joml.Vector3f turn = MotionBlur.turn(from, to);
        assertEquals(0.1f, turn.length(), 1e-4);
        assertTrue(new org.joml.Vector3f(turn).cross(0, 0, -1).x < 0);
        assertEquals(0, MotionBlur.turn(to, to).length(), 1e-6);
    }

    @Test void blurStartsWhereYouSaid() {
        assertEquals(1, MotionBlur.turnShare(0, 0));
        assertEquals(0, MotionBlur.turnShare(100, 120));
        assertEquals(1, MotionBlur.turnShare(200, 120), 1e-6);
        assertEquals(0, MotionBlur.rush(4.3f, 5));
        assertEquals(1, MotionBlur.rush(-40, 5));
    }

    @Test void tintStepsEachHaveTheirRow() {
        Set<Integer> rows = new HashSet<>();
        for (int i = 0; i < 8; i++) rows.add(DamageTint.row(i));
        assertEquals(8, rows.size());
        assertTrue(rows.stream().allMatch(r -> r >= 0 && r < 8));
        assertEquals(3, DamageTint.row(DamageTint.step(1)));
        assertEquals(7, DamageTint.step(0));
        assertEquals(0xB2, DamageTint.left(0.30f), 1); // the game's own strength
    }

    @Test void dashesStartAndEndInACorner() {
        for (double l = 0.05; l < 12; l += 0.13) assertEquals(1, Hitboxes.dashes(l) % 2);
    }

    @Test void waypointsComeOutOfTextAsTheyWentIn() {
        Waypoints.Point p = new Waypoints.Point();
        p.name = "Base 2";
        p.x = -120; p.y = 64; p.z = 3000;
        p.dimension = Waypoints.NETHER_ID;
        Waypoints.Point q = Waypoints.read(Waypoints.share(p), Waypoints.OVERWORLD);
        assertEquals("Base 2", q.name);
        assertArrayEquals(new int[]{-120, 64, 3000}, new int[]{q.x, q.y, q.z});
        assertEquals(Waypoints.NETHER_ID, q.dimension);
    }

    @Test void waypointsReadCoordinatesFromChat() {
        check("100, 70, -200", "Pasted", 100, 70, -200);
        check("Home: 1 2 3", "Home", 1, 2, 3);
        check("base x: 10 y: 20 z: -30", "base", 10, 20, -30);
        check("Spawn (12.5, 64.0, -7.25)", "Spawn", 12, 64, -7);
        for (String no : new String[]{null, "", "hello", "1 2", "1 2 x"}) assertNull(Waypoints.read(no, Waypoints.OVERWORLD));
    }

    private static void check(String text, String name, int x, int y, int z) {
        Waypoints.Point p = Waypoints.read(text, Waypoints.OVERWORLD);
        assertNotNull(p, text);
        assertEquals(name, p.name);
        assertArrayEquals(new int[]{x, y, z}, new int[]{p.x, p.y, p.z}, text);
        assertEquals(Waypoints.OVERWORLD, p.dimension);
    }

    @Test void netherLinkIsEightToOne() {
        Waypoints.Point p = new Waypoints.Point();
        p.x = -9; p.z = 80;
        assertNull(Waypoints.spot(p, Waypoints.NETHER_ID, false));
        assertArrayEquals(new double[]{-1.5, 0, 10.5}, Waypoints.spot(p, Waypoints.NETHER_ID, true));
        assertNull(Waypoints.spot(p, Waypoints.END, true));
    }

    @Test void edgeMarkersStayOnTheScreen() {
        for (int i = 0; i < 360; i += 7) {
            double[] e = Waypoints.edge(Math.cos(i) * 5, Math.sin(i) * 5, 640, 360);
            assertTrue(e[0] > 13.99 && e[0] < 626.01 && e[1] > 25.99 && e[1] < 334.01);
        }
    }

    @Test void oneServerHasOneListHoweverItsAddressIsTyped() {
        for (String same : new String[]{"play.example.net", "Play.Example.net", "play.example.net:25565", "play.example.net.", " play.example.net "})
            assertEquals("server play.example.net", Waypoints.server(same));
        assertEquals("server play.example.net:25570", Waypoints.server("play.example.net:25570"));
    }

    @Test void distancesNeverSayAThousandMetres() {
        assertEquals("999m", Waypoints.far(999.4));
        assertEquals("1.0km", Waypoints.far(999.6));
    }

    @Test void aPlaceWithoutANameStillHasOne() {
        Waypoints.Point p = new Waypoints.Point();
        p.name = " ";
        assertEquals("Waypoint", p.title());
        assertEquals("Waypoint 0 0 0 overworld", Waypoints.share(p));
    }
}
