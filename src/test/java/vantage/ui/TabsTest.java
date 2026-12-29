package vantage.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TabsTest {
    private static final int[] W = {50, 40, 60, 30, 45};

    @Test void theOpenTabNeverGoesInTheMoreList() {
        for (int room = 60; room < 260; room++)
            for (int open = 0; open < W.length; open++) {
                boolean[] k = MoreWidgets.Tabs.kept(W, 2, room, open);
                assertTrue(k[open]);
                int used = 0;
                for (int i = 0; i < W.length; i++) if (k[i]) used += W[i] + 2;
                assertTrue(used <= Math.max(room, W[open] + 2), "fits in " + room);
            }
    }

    @Test void theFirstTabsStayInOrder() {
        assertArrayEquals(new boolean[]{true, true, false, false, false}, MoreWidgets.Tabs.kept(W, 2, 100, 0));
        assertArrayEquals(new boolean[]{true, false, false, false, true}, MoreWidgets.Tabs.kept(W, 2, 100, 4));
    }
}
