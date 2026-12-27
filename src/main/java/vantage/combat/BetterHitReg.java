package vantage.combat;

import vantage.config.Prefs;
import vantage.ui.Theme;

import io.netty.channel.Channel;
import io.netty.channel.socket.SocketChannelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;

/**
 * "Optimizer" (called BetterHitReg before 1.3): keeps Nagle's algorithm off (TCP_NODELAY on) on the socket to the server you play on,
 * so small packets such as attacks leave the moment the game sends them.
 *
 * Vanilla already asks for TCP_NODELAY when it opens a connection, but only best effort (a failure is
 * ignored), and a proxy mod or another network mod can change the socket afterwards. Vantage sets it when
 * the connection opens and then checks the live game connection once a second, turning it back on if
 * anything turned it off. The status shown in the menu is read from that live socket, not remembered.
 *
 * Since 1.3.17 it also gives the thread that sends and receives the game's packets the same priority as the game's own thread, which vanilla
 * raises on a PC with more than 4 cores and leaves the network behind. When the PC is busy, a hit then doesn't wait for other work.
 *
 * TCP_NODELAY only affects packets you send (your attacks). Vantage never touches incoming packets, your
 * movement or knockback; since 1.3.4-beta.6 it also no longer marks packets as low-delay traffic (IP TOS).
 */
public final class BetterHitReg {
    private static volatile String status = "Not connected";
    private static volatile int color = Theme.DIM;
    private static int ticks;
    private static int lastPref = -1;

    private BetterHitReg() {}

    /** Implemented on Connection by ConnectionMixin. */
    public interface ChannelHolder {
        Channel vantage$channel();
    }

    public static String status() { return status; }

    /** A connection just opened (game connection, server-list ping, or a LAN guest on your world). */
    public static void onChannelActive(Channel channel) {
        if (!Prefs.HitReg.TCP_NODELAY.on()) return;
        try {
            if (channel.config() instanceof SocketChannelConfig socket) {
                first();
                if (!socket.isTcpNoDelay()) socket.setTcpNoDelay(true);
            }
        } catch (Exception e) {
            vantage.Vantage.LOG.warn("Could not set TCP_NODELAY", e);
        }
    }

    /** Client tick: once a second (and right after the setting changes), check the live game connection. */
    public static void tick(Minecraft mc) {
        int pref = Prefs.HitReg.TCP_NODELAY.on() ? 1 : 0;
        if (++ticks < 20 && pref == lastPref) return;
        ticks = 0;
        lastPref = pref;
        try {
            if (pref == 1) check(mc);
            else {
                putBack();
                set("Off", Theme.DIM);   // off means off: the connection isn't touched, not even to look
            }
        } catch (Throwable t) {
            set("Check failed: " + t.getClass().getSimpleName(), Theme.BAD);
            vantage.Vantage.LOG.debug("Optimizer failed", t);
        }
    }

    private static void check(Minecraft mc) {
        ClientPacketListener listener = mc.getConnection();
        Connection connection = listener == null ? null : listener.getConnection();
        Channel channel = connection instanceof ChannelHolder h ? h.vantage$channel() : null;
        if (channel == null || !channel.isOpen()) {
            set("Not connected", Theme.DIM);
            return;
        }
        if (!(channel.config() instanceof SocketChannelConfig socket)) {
            set("Not needed in singleplayer", Theme.DIM);
            return;
        }
        // Reading and setting the option are system calls on the socket: do them on the connection's own
        // network thread, so the game thread never waits on them. The status is volatile for this reason.
        if (!channel.eventLoop().inEventLoop()) {
            long asked = System.nanoTime();
            try {
                channel.eventLoop().execute(() -> {
                    try {
                        vantage.net.LinkHealth.waited(System.nanoTime() - asked);
                        if (channel.isOpen()) checkSocket(socket);
                    } catch (Throwable t) {
                        set("Check failed: " + t.getClass().getSimpleName(), Theme.BAD);
                        vantage.Vantage.LOG.debug("Optimizer failed", t);
                    }
                });
                return;
            } catch (java.util.concurrent.RejectedExecutionException closing) {
                return;   // the connection is shutting down; the next check sees it closed
            }
        }
        checkSocket(socket);
    }

    /** The network thread, when its priority was raised, and what it was. */
    private static volatile Thread raised;
    private static volatile int was;

    /** Network thread: not behind the game's own thread any more. */
    private static void first() {
        Thread t = Thread.currentThread();
        if (t.getPriority() >= Thread.MAX_PRIORITY) return;
        was = t.getPriority();
        raised = t;
        t.setPriority(Thread.MAX_PRIORITY);
    }

    private static void putBack() {
        Thread t = raised;
        if (t == null) return;
        raised = null;
        t.setPriority(was);
    }

    private static void checkSocket(SocketChannelConfig socket) {
        first();
        if (socket.isTcpNoDelay()) {
            set("On", Theme.GOOD);
            return;
        }
        socket.setTcpNoDelay(true);
        if (socket.isTcpNoDelay()) {
            vantage.Vantage.LOG.info("Optimizer: TCP_NODELAY was off on the game connection; turned it back on");
            set("On", Theme.GOOD);
        } else {
            set("Can't send right away", Theme.BAD);
        }
    }

    /** Whether it's on but couldn't do its job. */
    public static boolean failed() { return color == Theme.BAD; }

    private static void set(String s, int c) {
        status = s;
        color = c;
    }
}
