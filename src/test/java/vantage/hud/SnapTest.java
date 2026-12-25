package vantage.hud;

import org.junit.jupiter.api.Test;
import vantage.hud.HudModule.Box;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SnapTest {
    private static final Box BIG = new Box(100, 100, 80, 40);

    @Test void linesUpWithTheMiddleOfAnotherMod() {
        // 30 wide above BIG, whose middle is x 140: its left goes to 125
        Snap.Hit h = Snap.across(new Box(122, 40, 30, 14), List.of(BIG), 1000);
        assertEquals(125, h.pos());
        assertEquals(140, h.line());
        assertSame(BIG, h.with());
        // beside it: the middles are level
        assertEquals(113, Snap.down(new Box(400, 111, 30, 14), List.of(BIG), 1000).pos());
    }

    @Test void aMiddleBeatsAnEdgeThatIsAsClose() {
        // 74 wide: the left edges line up at 100 and the middles at 103
        assertEquals(103, Snap.across(new Box(102, 60, 74, 14), List.of(BIG), 1000).pos());
        assertEquals(100, Snap.across(new Box(99, 60, 74, 14), List.of(BIG), 1000).pos());
    }

    @Test void neighboursKeepAGap() {
        assertEquals(183, Snap.across(new Box(181, 110, 30, 14), List.of(BIG), 1000).pos());
        assertEquals(67, Snap.across(new Box(69, 110, 30, 14), List.of(BIG), 1000).pos());
        assertNull(Snap.across(new Box(183 + 5, 110, 31, 14), List.of(BIG), 1000));
    }

    @Test void edgesOfModsFarAwayDoNotCountButTheirMiddlesDo() {
        assertNull(Snap.across(new Box(102, 400, 30, 14), List.of(BIG), 1000));
        assertEquals(125, Snap.across(new Box(123, 400, 30, 14), List.of(BIG), 1000).pos());
    }

    @Test void theScreensMiddleAndEdges() {
        Snap.Hit h = Snap.across(new Box(487, 10, 30, 14), List.of(), 1000);
        assertEquals(485, h.pos());
        assertNull(h.with());
        // never pushed off the screen
        assertNull(Snap.across(new Box(0, 10, 90, 14), List.of(new Box(10, 60, 60, 10)), 1000));
    }
}
