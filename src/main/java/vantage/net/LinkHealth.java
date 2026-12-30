package vantage.net;

import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import vantage.ui.Theme;

import java.net.InetSocketAddress;

/** What your connection is like right now, and whether a delay is your internet or the server (a best guess). Only looks at what arrives. */
public final class LinkHealth {
    private static final LinkMeter METER = new LinkMeter();
    /** The connection you're playing on: server list pings use connections of their own. */
    private static volatile Connection game;
    private static volatile int ping = -1;
    private static volatile boolean local, proxy;
    private static int ticks;

    public enum Verdict {
        NONE("Not connected", Theme.DIM), LOCAL("Singleplayer", Theme.DIM), GOOD("Good", Theme.GOOD),
        SILENT("No answer", Theme.BAD), SERVER("Server is lagging", Theme.WARN),
        SPIKES("Internet spikes", Theme.WARN), FAR("High ping", Theme.WARN);

        public final String text;
        public final int color;

        Verdict(String text, int color) { this.text = text; this.color = color; }
    }

    private LinkHealth() {}

    /** Network thread, for every packet the game receives. */
    public static void onPacket(Connection c, Packet<?> p) {
        if (c != game) return;
        long now = System.nanoTime();
        METER.packet(now);
        if (p instanceof ClientboundSetTimePacket t) METER.time(t.gameTime(), now);
    }

    public static void tick(Minecraft mc) {
        var listener = mc.getConnection();
        Connection c = listener == null ? null : listener.getConnection();
        if (c != game) {
            METER.reset();
            ping = -1;
            ticks = 0;
            game = c;
            local = c != null && (mc.hasSingleplayerServer() || c.isMemoryConnection());
            proxy = c != null && !local && c.getRemoteAddress() instanceof InetSocketAddress a && a.getAddress() != null && a.getAddress().isLoopbackAddress();
        }
        if (c == null || ++ticks % 20 != 0 || mc.player == null) return;
        var me = listener.getPlayerInfo(mc.player.getUUID());
        ping = me == null ? -1 : me.getLatency();
    }

    /** Whether the connection stopped for a moment between these two times. */
    public static boolean spiked(long fromNs, long toNs) { return METER.spiked(fromNs, toNs); }

    public static Verdict verdict() {
        if (game == null) return Verdict.NONE;
        if (local) return Verdict.LOCAL;
        long now = System.nanoTime();
        return judge(METER.silentMs(now), METER.tps(), METER.recent(now, 30_000_000_000L), ping);
    }

    /** The most likely cause of a delay, worst first. */
    static Verdict judge(long silentMs, double tps, int spikes, int ping) {
        if (silentMs > 0) return Verdict.SILENT;
        if (tps >= 0 && tps < 17) return Verdict.SERVER;
        if (spikes >= 2) return Verdict.SPIKES;
        if (ping >= 150) return Verdict.FAR;
        return Verdict.GOOD;
    }

    // ------------------------------------------------------------------ the Connection page

    public static String status() {
        Verdict v = verdict();
        if (v == Verdict.SILENT) return String.format("No answer for %.1f s", METER.silentMs(System.nanoTime()) / 1000.0);
        return v == Verdict.GOOD && proxy ? "Good, by proxy" : v.text;
    }

    public static int statusColor() { return verdict().color; }

    public static String ping() { return local || game == null || ping < 0 ? "-" : ping + " ms"; }

    /** Lag spikes in the last 30 seconds, or -1 when you're not on a server. */
    public static int spikes() { return local || game == null ? -1 : METER.recent(System.nanoTime(), 30_000_000_000L); }

    public static String serverSpeed() {
        double tps = game == null ? -1 : METER.tps();
        return tps < 0 ? "-" : String.format("%.1f TPS", tps);
    }

    public static int serverColor() {
        double tps = game == null ? -1 : METER.tps();
        return tps < 0 ? Theme.DIM : tps >= 19 ? Theme.GOOD : tps >= 17 ? Theme.WARN : Theme.BAD;
    }
}
