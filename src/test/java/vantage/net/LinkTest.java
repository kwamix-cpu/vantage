package vantage.net;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LinkTest {
    private static final long MS = 1_000_000L;

    /** Packets every {@code step} ms from {@code from} to {@code to}. */
    private static void steady(LinkMeter m, long from, long to, long step) { for (long t = from; t <= to; t += step) m.packet(t * MS); }

    @Test void aSilenceInABusyFightIsALagSpike() {
        LinkMeter m = new LinkMeter();
        steady(m, 0, 5000, 50);
        steady(m, 5700, 8000, 50);
        assertTrue(m.spiked(5100 * MS, 5300 * MS), "sent while nothing arrived");
        assertFalse(m.spiked(6000 * MS, 6600 * MS), "sent after it was over");
        assertFalse(m.spiked(3000 * MS, 3400 * MS), "sent well before");
        assertEquals(1, m.recent(8000 * MS, 30_000 * MS));
        assertEquals(0, m.recent(40_000 * MS, 30_000 * MS));
    }

    @Test void aSpikeStillGoingOnCounts() {
        LinkMeter m = new LinkMeter();
        steady(m, 0, 5000, 50);
        assertFalse(m.spiked(5000 * MS, 5200 * MS));
        assertTrue(m.spiked(5000 * MS, 5600 * MS));
        assertEquals(0, m.silentMs(6000 * MS));
        assertEquals(2000, m.silentMs(7000 * MS));
    }

    @Test void nothingAtAllSinceTheHitIsLagEvenWhenItsQuiet() {
        LinkMeter m = new LinkMeter();
        steady(m, 0, 6000, 300);
        assertTrue(m.spiked(6010 * MS, 6500 * MS));
        assertFalse(m.spiked(6010 * MS, 6350 * MS));
        LinkMeter timeOnly = new LinkMeter();
        steady(timeOnly, 0, 20_000, 1000);
        assertFalse(timeOnly.spiked(20_010 * MS, 20_500 * MS));
    }

    @Test void aServerThatOnlySendsTheTimeIsNotLagging() {
        LinkMeter m = new LinkMeter();
        steady(m, 0, 20_000, 1000);
        assertFalse(m.spiked(15_100 * MS, 15_900 * MS));
        // only the very first second had nothing to compare it with
        assertTrue(m.recent(20_000 * MS, 18_000 * MS) == 0);
    }

    @Test void tpsFollowsTheServersClock() {
        LinkMeter m = new LinkMeter();
        assertEquals(-1, m.tps());
        for (int i = 0; i < 12; i++) m.time(1000 + 20L * i, i * 1000 * MS);
        assertEquals(20, m.tps(), 0.01);
        LinkMeter slow = new LinkMeter();
        for (int i = 0; i < 12; i++) slow.time(1000 + 20L * i, i * 2000 * MS);
        assertEquals(10, slow.tps(), 0.01);
        slow.time(5, 25_000 * MS);   // another world
        assertEquals(-1, slow.tps());
    }

    @Test void theWorstCauseIsNamed() {
        assertEquals(LinkHealth.Verdict.GOOD, LinkHealth.judge(0, 20, 0.1, 0, 48));
        assertEquals(LinkHealth.Verdict.GOOD, LinkHealth.judge(0, -1, -1, 1, -1));
        assertEquals(LinkHealth.Verdict.SILENT, LinkHealth.judge(2000, 10, 50, 5, 400));
        assertEquals(LinkHealth.Verdict.PC, LinkHealth.judge(0, 20, 30, 0, 48));
        assertEquals(LinkHealth.Verdict.SERVER, LinkHealth.judge(0, 12, 0.1, 3, 48));
        assertEquals(LinkHealth.Verdict.SPIKES, LinkHealth.judge(0, 20, 0.1, 2, 48));
        assertEquals(LinkHealth.Verdict.FAR, LinkHealth.judge(0, 20, 0.1, 0, 180));
    }

    @Test void onlyAClearlyFasterAddressIsWorthIt() {
        assertEquals(0, FastAddress.pick(new double[] {40, 35, 45}));
        assertEquals(1, FastAddress.pick(new double[] {40, 20, 25}));
        assertEquals(2, FastAddress.pick(new double[] {-1, -1, 300}), "the game's address doesn't answer");
        assertEquals(0, FastAddress.pick(new double[] {-1, -1}));
        assertEquals(0, FastAddress.pick(new double[] {40, -1}));
    }

    @Test void anAddressThatAnswersBeatsOneThatDoesNot() throws Exception {
        InetAddress dead = InetAddress.getByName("127.0.0.2"), alive = InetAddress.getByName("127.0.0.1");
        try (ServerSocket s = new ServerSocket()) {
            s.bind(new InetSocketAddress(alive, 0));
            assertEquals(alive, FastAddress.fastest(List.of(dead, alive), s.getLocalPort()));
        }
    }

    @Test void updatesWaitForAQuietMoment() {
        long now = 100 * 60_000L;
        assertTrue(Quiet.downloads(false, now, now, now));
        assertFalse(Quiet.downloads(true, now, now - 5 * 60_000, 0));
        assertFalse(Quiet.downloads(true, now, now - 40 * 60_000, now - 30_000), "just fought");
        assertTrue(Quiet.downloads(true, now, now - 40 * 60_000, now - 5 * 60_000));
    }
}
