package vantage.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CountTest {
    @Test void oneIsNotMany() {
        assertEquals("1 fight", Theme.count(1, "fight"));
        assertEquals("0 fights", Theme.count(0, "fight"));
        assertEquals("2 fights", Theme.count(2, "fight"));
    }
}
