package vantage.config;

import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CardSwitchTest {
    private static final BoolOption card = new BoolOption("test.card", "Card", "", true);
    private static final BoolOption stack = new BoolOption("test.stack", "Stack", "", true);
    private static final IntOption size = new IntOption("test.size", "Size", "", 100, 50, 200, 5, null);

    static { stack.under(card, false); size.under(card, 100); }

    @BeforeEach void start() {
        card.set(true);
        stack.lock(null);
        stack.reset();
        size.reset();
    }

    @Test void offCountsAsTheGamesOwnAndKeepsYours() {
        size.set(150);
        card.set(false);
        assertFalse(stack.on());
        assertEquals(100, size.i());
        assertEquals(150, size.toJson().getAsInt());
        card.set(true);
        assertTrue(stack.on());
        assertEquals(150, size.i());
    }

    @Test void changingAnOptionSwitchesItsCardOn() {
        card.set(false);
        stack.toggle();
        assertTrue(card.on());
        assertTrue(stack.on());
        card.set(false);
        size.reset();
        assertFalse(card.on());
    }

    @Test void theTeamsLockWins() {
        card.set(false);
        stack.lock(new JsonPrimitive(true), false, null);
        assertTrue(stack.on());
    }

    @Test void onlyAFlipByThePlayerCounts() {
        BoolOption o = new BoolOption("test.flip", "Flip", "", true);
        int[] n = {0};
        o.onFlip(() -> n[0]++);
        o.set(false);
        o.fromJson(new JsonPrimitive(true));
        o.reset();
        assertEquals(0, n[0]);
        o.toggle();
        assertEquals(1, n[0]);
        o.lock(new JsonPrimitive(true));
        o.toggle();
        assertEquals(1, n[0]);
    }
}
