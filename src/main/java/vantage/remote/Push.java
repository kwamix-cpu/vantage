package vantage.remote;

import net.minecraft.client.Minecraft;
import vantage.Vantage;
import vantage.badge.Presence;
import vantage.config.Prefs;

import java.net.URI;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ThreadLocalRandom;

/**
 * An open line to the check-in server, so a gift or a message reaches you right away instead of at your next check-in.
 * The server says "now" (something is waiting for you) or "all" (something changed for everyone), and what it is comes with
 * the check-in that follows; "chat" and "party" (something new there); and "board:" with the leaderboard you're looking at.
 * The game only says which leaderboard that is. Without this line everything still arrives, just later.
 */
final class Push {
    private Push() {}

    private static final long PING_MS = 50_000, DEAD_MS = 150_000;

    private static volatile WebSocket line;
    private static volatile boolean opening;
    private static volatile long nextTry, heardAt;
    private static volatile int fails;
    /** When to check in because the server said so; 0 for not waiting. */
    private static volatile long checkInAt;
    private static String openFor;
    /** The leaderboard you're looking at, said again on a new line. */
    private static volatile String watching;

    static boolean open() { return line != null; }

    /** "board <season or -> <tournament or ->", or null for none. */
    static void watch(String board) {
        watching = board;
        WebSocket w = line;
        if (w != null) say(w, board == null ? "board off" : board);
    }

    private static void say(WebSocket w, String s) {
        try {
            w.sendText(s, true);
        } catch (RuntimeException e) {   // still sending the one before; the page asks by itself then
            Vantage.LOG.debug("couldn't say {}", s, e);
        }
    }

    /** Words that aren't about checking in. */
    private static boolean heard(String word) {
        Minecraft mc = Minecraft.getInstance();
        if (word.equals("chat")) mc.execute(Chats::soon);
        else if (word.equals("party")) mc.execute(Community::soon);
        else if (word.startsWith("board:")) mc.execute(() -> Boards.said(word.substring(6)));
        else return false;
        return true;
    }
    private static long pingedAt;

    /** Game thread, every tick. */
    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        long at = checkInAt;
        if (at != 0 && now >= at) {
            checkInAt = 0;
            if (mc.player != null) Presence.now(); else Live.soon();   // in the menus there's no check-in, but what you own can come
        }
        String tok = Hub.token(), url = Hub.address();
        boolean want = tok != null && !url.isEmpty() && Prefs.Tweaks.CHECK_IN.on() && !Remote.paused();
        WebSocket w = line;
        if (w != null) {
            if (!want || !tok.equals(openFor) || now - heardAt > DEAD_MS) {
                line = null;
                w.abort();
                nextTry = now + 1_000;
            } else if (now - pingedAt > PING_MS) {
                pingedAt = now;
                w.sendPing(ByteBuffer.allocate(0));
            }
            return;
        }
        if (!want || opening || now < nextTry || mc.player == null && !Community.in() && !Chats.looking()) return;
        opening = true;
        openFor = tok;
        pingedAt = now;
        try {
            Hub.HTTP.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(15)).header("x-tok", tok).header("User-Agent", "Vantage")
                    .buildAsync(URI.create(url.replaceFirst("^http", "ws") + "/push"), new Ear())
                    .whenComplete((ws, e) -> {
                        if (e != null) {
                            Vantage.LOG.debug("couldn't open the line to the check-in server", e);
                            later();
                        }
                        opening = false;
                    });
        } catch (RuntimeException e) {
            later();
            opening = false;
        }
    }

    /** Tries again after half a minute, then after longer and longer, up to half an hour; not everyone at the same moment. */
    private static void later() {
        long wait = Math.min(30 * 60_000L, 30_000L << Math.min(fails++, 6));
        nextTry = System.currentTimeMillis() + wait / 2 + ThreadLocalRandom.current().nextLong(wait / 2);
    }

    /** How long to wait before checking in after this word, or -1 for a word this version doesn't know. */
    static long delay(String word) {
        return switch (word) {
            case "now" -> 0;
            case "all" -> ThreadLocalRandom.current().nextLong(5_000);
            default -> -1;
        };
    }

    private static final class Ear implements WebSocket.Listener {
        private final StringBuilder word = new StringBuilder();
        private long openedAt;

        @Override public void onOpen(WebSocket ws) {
            heardAt = openedAt = System.currentTimeMillis();
            line = ws;
            String b = watching;
            if (b != null) say(ws, b);
            ws.request(1);
        }

        @Override public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            heardAt = System.currentTimeMillis();
            if (word.length() < 500_000) word.append(data);
            if (last) {
                String w = word.toString();
                word.setLength(0);
                word.trimToSize();
                long d = heard(w) ? -1 : delay(w);
                long at = heardAt + d;
                if (d >= 0 && (checkInAt == 0 || at < checkInAt)) checkInAt = at;
            }
            ws.request(1);
            return null;
        }

        @Override public CompletionStage<?> onPong(WebSocket ws, ByteBuffer data) {
            heardAt = System.currentTimeMillis();
            ws.request(1);
            return null;
        }

        @Override public CompletionStage<?> onClose(WebSocket ws, int code, String why) {
            gone(ws);
            return null;
        }

        @Override public void onError(WebSocket ws, Throwable e) { gone(ws); }

        private void gone(WebSocket ws) {
            if (line != ws) return;
            line = null;
            if (System.currentTimeMillis() - openedAt > 60_000) fails = 0;   // it worked, so this isn't a server that refuses it
            later();
        }
    }
}
