package vantix.start;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphicsTest {
    @Test void cards() {
        for (String card : new String[]{"NVIDIA (0x10de) NVIDIA GeForce RTX 3060", "AMD Radeon RX 6600", "AMD Radeon(TM) RX 580 Series", "Radeon RX Vega 56", "Intel(R) Arc(TM) A750 Graphics", "Intel Arc B580", "AMD Radeon Pro W6800"})
            assertTrue(Dedicated.is(card), card);
        for (String card : new String[]{"Intel(R) UHD Graphics 620", "AMD Radeon(TM) Graphics", "AMD Radeon RX Vega 10 Graphics", "Radeon Vega 8", "Intel(R) Arc(TM) Graphics", "Microsoft Basic Render Driver"})
            assertFalse(Dedicated.is(card), card);
    }
}
