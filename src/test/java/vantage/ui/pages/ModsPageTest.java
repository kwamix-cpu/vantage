package vantage.ui.pages;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModsPageTest {
    private static List<String> sort(int how) {
        return ModsPage.sorted(List.of("Zoom", "chat", "CPS", "Light"), how, x -> x, x -> x.equals("Light") || x.equals("chat"));
    }

    @Test void sortsTheCards() {
        assertEquals(List.of("Zoom", "chat", "CPS", "Light"), sort(ModsPage.DEFAULT));
        assertEquals(List.of("chat", "CPS", "Light", "Zoom"), sort(ModsPage.A_TO_Z));
        assertEquals(List.of("Zoom", "Light", "CPS", "chat"), sort(ModsPage.Z_TO_A));
        assertEquals(List.of("chat", "Light", "Zoom", "CPS"), sort(ModsPage.ON_FIRST));
    }
}
