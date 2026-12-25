package vantage.net;

import vantage.config.Prefs;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * For a server name with more than one address: which of them answers fastest. The game always takes the first. Each is
 * connected to once, at the same time, when you join; the answer is kept until the game closes. Only addresses of the same
 * kind (IPv4 or IPv6) are compared, so your own address on the server never changes.
 */
public final class FastAddress {
    private static final int MOST = 4, TIMEOUT_MS = 500;
    /** Not worth leaving the game's own choice for less. */
    private static final double WORTH_MS = 10;
    private static final Map<String, InetAddress> KEPT = new ConcurrentHashMap<>();

    private FastAddress() {}

    /** The address to join instead, or null to keep the game's. Only on the thread that joins, never for server list pings. */
    public static InetSocketAddress better(InetSocketAddress first, Predicate<InetSocketAddress> allowed) {
        if (!Prefs.HitReg.FAST_ADDRESS.on() || !Thread.currentThread().getName().startsWith("Server Connector")) return null;
        InetAddress a = first.getAddress();
        String host = first.getHostString();
        if (a == null || host.equals(a.getHostAddress())) return null;   // joined by its numbers
        try {
            List<InetAddress> all = new ArrayList<>();
            all.add(a);
            for (InetAddress x : InetAddress.getAllByName(host)) {
                if (x.getClass() == a.getClass() && !all.contains(x) && allowed.test(new InetSocketAddress(x, first.getPort()))) all.add(x);
            }
            if (all.size() < 2) return null;
            String key = host + ":" + first.getPort();
            InetAddress kept = KEPT.get(key);
            if (kept == null || !all.contains(kept)) {
                kept = fastest(all.subList(0, Math.min(MOST, all.size())), first.getPort());
                KEPT.put(key, kept);
            }
            return kept.equals(a) ? null : new InetSocketAddress(kept, first.getPort());
        } catch (Exception e) {
            vantage.Vantage.LOG.debug("couldn't compare the server's addresses", e);
            return null;
        }
    }

    static InetAddress fastest(List<InetAddress> all, int port) throws InterruptedException {
        double[] ms = new double[all.size()];
        java.util.Arrays.fill(ms, -1);
        CountDownLatch left = new CountDownLatch(all.size());
        for (int i = 0; i < all.size(); i++) {
            int n = i;
            Thread t = new Thread(() -> {
                try (Socket s = new Socket()) {
                    long t0 = System.nanoTime();
                    s.connect(new InetSocketAddress(all.get(n), port), TIMEOUT_MS);
                    double took = (System.nanoTime() - t0) / 1e6;
                    synchronized (ms) { ms[n] = took; }
                } catch (Exception ignored) {
                    // no answer: it stays out of the running
                } finally {
                    left.countDown();
                }
            }, "Vantage address check");
            t.setDaemon(true);
            t.start();
        }
        left.await(TIMEOUT_MS + 100, TimeUnit.MILLISECONDS);
        synchronized (ms) { return all.get(pick(ms)); }
    }

    /** Which to use, given how long each took (-1: no answer). The first is the game's own choice. */
    static int pick(double[] ms) {
        int best = 0;
        for (int i = 1; i < ms.length; i++) if (ms[i] >= 0 && (ms[best] < 0 || ms[i] < ms[best])) best = i;
        return ms[0] >= 0 && ms[0] - ms[best] < WORTH_MS ? 0 : best;
    }
}
