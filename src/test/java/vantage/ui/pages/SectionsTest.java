package vantage.ui.pages;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SectionsTest {
    @Test void aHiddenSectionOpensTheFirstOneYouHave() {
        assertEquals(2, Tabbed.shown(2, new boolean[]{false, false, false}));
        assertEquals(0, Tabbed.shown(2, new boolean[]{false, false, true}));
        assertEquals(1, Tabbed.shown(0, new boolean[]{true, false, false}));
        assertEquals(-1, Tabbed.shown(0, new boolean[]{true, true}));
    }

    private static boolean in(String area, String tool) { return StaffPage.toolNames(area).contains(tool); }

    @Test void staffToolsAreWhereYouLookForThem() {
        for (String t : List.of("Chat", "To-do", "Roles", "Applications", "Staff log")) assertTrue(in("Team", t), t);
        for (String t : List.of("Crash reports", "Feedback")) assertTrue(in("Reports", t), t);
        for (String t : List.of("Popups", "Announcement", "Ask to update")) assertTrue(in("Posts", t), t);
        assertTrue(in("Players", "Blocked players"));
        for (String t : List.of("History", "Maintenance", "Backups")) assertTrue(in("Safety", t), t);
        assertTrue(in("Mod Mode", "See it as a player"));
    }

    @Test void noStaffToolIsThereTwice() {
        Set<String> seen = new HashSet<>();
        for (String a : StaffPage.areaNames()) for (String t : StaffPage.toolNames(a)) assertTrue(seen.add(t), t);
        assertEquals(87, seen.size(), "a tool got lost, or a new one needs counting");
    }
}
