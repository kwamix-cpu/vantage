package vantage.map;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WorldMapTest {
    @Test void theSpiralReachesEveryChunkOnceNearestFirst() {
        Set<Long> seen = new HashSet<>();
        int before = 0;
        for (int i = 0; i < 33 * 33; i++) {
            int[] o = WorldMap.spiral(i);
            int ring = Math.max(Math.abs(o[0]), Math.abs(o[1]));
            assertTrue(ring >= before && ring <= 16, i + " is at " + o[0] + " " + o[1]);
            before = ring;
            assertTrue(seen.add((long) o[0] << 32 | o[1] & 0xFFFFFFFFL), "twice: " + i);
        }
    }

    @Test void placesThatOnlyDifferInOddLettersKeepTheirOwnFolders() {
        assertEquals("minecraft_overworld", WorldMap.name("minecraft_overworld"));
        assertNotEquals(WorldMap.name("server a:1"), WorldMap.name("server a_1"));
        assertFalse(WorldMap.name("server ../../x").contains("/"));
    }

    @Test void slopesFacingNorthAreInShade() {
        assertEquals(1, WorldMap.hill(70, 70));
        assertTrue(WorldMap.hill(72, 70) > 1);
        assertEquals(0.62f, WorldMap.hill(10, 90));
        assertEquals(1, WorldMap.hill(70, Integer.MIN_VALUE));
    }

    @Test void aSearchReadsCoordinates() {
        assertArrayEquals(new double[]{120.5, -339.5}, WorldMapScreen.xz("120 -340"));
        assertArrayEquals(new double[]{120.5, -339.5}, WorldMapScreen.xz("X: 120, Y: 64, Z: -340"));
        assertNull(WorldMapScreen.xz("Base 2 5"));
        assertNull(WorldMapScreen.xz("120"));
    }

    @Test void farWaypointsWaitAtTheEdge() {
        assertArrayEquals(new double[]{0, 40}, MinimapHud.keep(0, 400, true, 40), 1e-9);
        assertArrayEquals(new double[]{40, 20}, MinimapHud.keep(80, 40, false, 40), 1e-9);
        assertArrayEquals(new double[]{3, 4}, MinimapHud.keep(3, 4, true, 40), 1e-9);
    }
}
