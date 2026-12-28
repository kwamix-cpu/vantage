package vantage.ui.pages;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointNameTest {
    private static final String LONG = "The long bridge by the old village"; // 34

    @Test void whatYouTypeReplacesTheNameItCameWith() {
        assertEquals("B", WaypointsPage.named("Waypoint 1", "Waypoint 1B", true));
        assertEquals("Waypoint ", WaypointsPage.named("Waypoint 1", "Waypoint ", true), "Backspace still edits it");
        assertEquals("Waypoint 1B", WaypointsPage.named("Waypoint 1", "Waypoint 1B", false));
    }

    @Test void aLongPasteIsOnlyCutAtTheEnd() {
        assertEquals(LONG.substring(0, 32), WaypointsPage.named("Waypoint 1", "Waypoint 1" + LONG, true));
        assertEquals(LONG.substring(0, 32), WaypointsPage.named("", LONG, false));
    }
}
