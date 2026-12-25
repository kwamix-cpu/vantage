package vantage.net;

import net.minecraft.client.Minecraft;
import vantage.combat.FightTracker;
import vantage.config.Prefs;

/** Keeps Vantage's own internet use out of the way while you play, and asks the server for less during a fight (Low ping mode). */
public final class Quiet {
    /** The render distance the server is asked for during a fight. */
    static final int FIGHT_CHUNKS = 4;
    /** Back to normal this long after the fight: a rematch doesn't load the same chunks again. */
    static final long AFTER_MS = 10_000;
    /** After this long on a server without leaving it, an update may download when nobody has fought for a while. */
    static final long PATIENCE_MS = 30 * 60_000, CALM_MS = 2 * 60_000;

    private static volatile boolean fighting, onServer;
    private static volatile long foughtAt, joinedAt;
    private static volatile boolean fewer;

    private Quiet() {}

    public static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        boolean server = mc.getConnection() != null && !mc.hasSingleplayerServer();
        if (server && !onServer) joinedAt = now;
        onServer = server;
        fighting = server && FightTracker.active();
        if (fighting) foughtAt = now;
        if (mc.player == null || !server) {
            fewer = false;
            return;
        }
        boolean want = Prefs.HitReg.LOW_PING.on() && now - foughtAt < AFTER_MS;
        if (want != fewer) {
            fewer = want;
            mc.options.broadcastOptions();   // the game's own "my settings changed" message
        }
    }

    public static boolean fighting() { return fighting; }

    /** The render distance to tell the server. */
    public static int chunks(int yours) { return fewer ? Math.min(yours, FIGHT_CHUNKS) : yours; }

    /** Background threads: waits for the fight to end, but never longer than this. */
    public static void waitForBreak(long maxMs) {
        long end = System.currentTimeMillis() + maxMs;
        while (fighting && System.currentTimeMillis() < end) {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /** May an update download now? */
    public static boolean downloads() { return downloads(onServer, System.currentTimeMillis(), joinedAt, foughtAt); }

    static boolean downloads(boolean onServer, long now, long joinedAt, long foughtAt) {
        return !onServer || now - joinedAt > PATIENCE_MS && now - foughtAt > CALM_MS;
    }
}
