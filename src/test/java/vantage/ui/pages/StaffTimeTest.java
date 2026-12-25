package vantage.ui.pages;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StaffTimeTest {
    @Test void readsTimesFromNow() {
        long now = System.currentTimeMillis();
        assertEquals(now + 7_200_000, StaffCreate.time("2h"), 2000);
        assertEquals(now + 3 * 86_400_000L, StaffCreate.time(" 3 D "), 2000);
        assertEquals(0, StaffCreate.time(""));
        assertEquals(-1, StaffCreate.time("soon"));
        assertEquals(-1, StaffCreate.time("2026-13-40 10:00"));
    }

    @Test void aDateGoesThereAndBack() {
        assertEquals("2026-12-31 18:00", StaffCreate.show(StaffCreate.time("2026-12-31 18:00")));
        assertEquals("2026-12-31 00:00", StaffCreate.show(StaffCreate.time("2026-12-31")));
    }

    @Test void namesInCosmeticsMatchTheServer() { assertEquals("blue-fire", StaffCreate.slug("Blue Fire!")); }

    @Test void voteAnswersGoInTheirOwnBoxes() {
        assertEquals("Yes", StaffCreate.withPart("", 0, "Yes"));
        assertEquals("Yes|No", StaffCreate.withPart("Yes", 1, "No"));
        assertEquals("A||C", StaffCreate.withPart("A", 2, "C"));
        assertEquals("A", StaffCreate.withPart("A|B", 1, ""));
        assertEquals("a/b", StaffCreate.withPart("", 0, "a|b"));
        assertEquals("No", StaffCreate.part("Yes|No", 1));
        assertEquals("", StaffCreate.part("Yes", 3));
    }
}
