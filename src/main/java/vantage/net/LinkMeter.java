package vantage.net;

/**
 * How steadily packets arrive from the server, worked out from their arrival times alone: silences long enough to be a
 * lag spike, and how fast the server is ticking. Nothing is sent and no packet is changed. Times are System.nanoTime.
 */
final class LinkMeter {
    private static final long MS = 1_000_000L;
    /** Shorter silences than this are never called a lag spike. */
    static final long SPIKE_NS = 400 * MS;
    /** A quiet server only sends the time once a second: silences count as usual up to this long. */
    private static final long USUAL_CAP_NS = 600 * MS;
    private static final long WINDOW_NS = 5000 * MS;

    private long last = -1;
    /** The longest silence in this window and the one before it: what's usual on this server. */
    private long windowAt, windowMax, beforeMax;
    private final long[] from = new long[8], to = new long[8];
    private int spikes;

    private final long[] tickAt = new long[11], tick = new long[11];
    private int ticks;

    /** A packet arrived. */
    synchronized void packet(long now) {
        if (last >= 0) {
            long gap = now - last;
            if (gap >= limit()) {
                from[spikes % from.length] = last;
                to[spikes % to.length] = now;
                spikes++;
            }
            if (now - windowAt > WINDOW_NS) {
                beforeMax = windowMax;
                windowMax = 0;
                windowAt = now;
            }
            windowMax = Math.max(windowMax, Math.min(gap, USUAL_CAP_NS));
        } else {
            windowAt = now;
        }
        last = now;
    }

    private long limit() { return Math.max(SPIKE_NS, 2 * Math.max(windowMax, beforeMax)); }

    /** The server said what tick it's on (about once a second). */
    synchronized void time(long gameTime, long now) {
        if (ticks > 0) {
            int p = (ticks - 1) % tick.length;
            double passed = (now - tickAt[p]) / 1e9, done = gameTime - tick[p];
            // another world, or a server that sets its own time: start again
            if (done <= 0 || done > passed * 20 + 60) ticks = 0;
        }
        tick[ticks % tick.length] = gameTime;
        tickAt[ticks % tick.length] = now;
        ticks++;
    }

    /** Ticks a second over the last ten seconds or so, at most 20, or -1 when it isn't known yet. */
    synchronized double tps() {
        if (ticks < 4) return -1;
        int newest = (ticks - 1) % tick.length, oldest = ticks < tick.length ? 0 : ticks % tick.length;
        double seconds = (tickAt[newest] - tickAt[oldest]) / 1e9;
        return seconds <= 0 ? -1 : Math.min(20, (tick[newest] - tick[oldest]) / seconds);
    }

    /** Was there a lag spike at any moment between these two times (one still going on counts)? */
    synchronized boolean spiked(long start, long end) {
        for (int i = 0; i < Math.min(spikes, from.length); i++) if (from[i] <= end && to[i] >= start) return true;
        if (last < 0 || last > end) return false;
        // nothing at all since the start: a silence a bit longer than usual already says enough
        long usual = Math.max(windowMax, beforeMax);
        return end - last >= (last <= start + 50 * MS ? Math.max(SPIKE_NS, usual + usual / 5) : limit());
    }

    /** Lag spikes that ended in the last {@code ns}. */
    synchronized int recent(long now, long ns) {
        int n = 0;
        for (int i = 0; i < Math.min(spikes, to.length); i++) if (now - to[i] <= ns) n++;
        return n;
    }

    /** How long the server has been silent, in ms, or 0 when that's normal. */
    synchronized long silentMs(long now) {
        return last < 0 || now - last < Math.max(limit(), 1500 * MS) ? 0 : (now - last) / MS;
    }

    synchronized void reset() {
        last = -1;
        windowMax = beforeMax = 0;
        spikes = ticks = 0;
    }
}
