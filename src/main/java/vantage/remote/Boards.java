package vantage.remote;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import vantage.Vantage;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.data.FightRecord;

import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Consumer;

/**
 * Leaderboards that move while you look at one, and the 3D replays of leaderboard wins that staff can check (2.0.1). While a leaderboard
 * is on screen the game says so on its open line, and the server sends that board again whenever a fight changes it.
 */
public final class Boards {
    private Boards() {}

    private static final long AGAIN = 10 * 60_000L;

    private static String watching, looked;
    private static long lookedAt, saidAt, checkAt;
    /** Gets the leaderboards the server sends. */
    public static Consumer<JsonObject> show = b -> {};

    /** This leaderboard is being drawn: a season's id or null for the one now, and a tournament's or null. */
    public static void look(String season, String event) {
        looked = "board " + (season == null || season.isEmpty() ? "-" : season) + " " + (event == null || event.isEmpty() ? "-" : event);
        lookedAt = System.currentTimeMillis();
    }

    /** The server sends it by itself. */
    public static boolean live() { return watching != null && Push.open() && Chats.works(); }

    static void said(String json) {
        try {
            JsonObject b = JsonParser.parseString(json).getAsJsonObject();
            if (watching != null) show.accept(b);
        } catch (RuntimeException e) {
            Vantage.LOG.debug("couldn't read a leaderboard", e);
        }
    }

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        String want = now - lookedAt < 1_000 ? looked : null;
        if (!java.util.Objects.equals(want, watching) || want != null && now - saidAt > AGAIN) {
            watching = want;
            saidAt = now;
            Push.watch(want);
        }
        if (checkAt != 0 && now > checkAt && !vantage.net.Quiet.fighting()) {   // a result that counts gets there soon, not at the next check-in
            checkAt = 0;
            vantage.badge.Presence.now();
        }
        if (!sending && !FIGHTS.isEmpty() && !vantage.net.Quiet.fighting()) send(FIGHTS.poll());
    }

    /** A fight ended with a result: it counts once nothing can change it any more. */
    static void fightEnded() { if (Hub.signedIn() && !Hub.blockedOnline()) checkAt = System.currentTimeMillis() + 21_000; }

    // ------------------------------------------------------------------ fights staff can check

    private static final ArrayDeque<FightRecord> FIGHTS = new ArrayDeque<>();
    private static boolean sending;

    /** You're in the top of the leaderboard, so the server keeps these wins for staff. */
    static void keep(List<FightRecord> wins) {
        for (FightRecord f : wins) if (f.has3d() && FIGHTS.size() < 20) FIGHTS.add(f);
        if (FIGHTS.isEmpty() || Prefs.Community.FIGHTS_TOLD.on()) return;
        Prefs.Community.FIGHTS_TOLD.set(true);
        Settings.save();
        Live.say("\u00a7fYou're in the leaderboard's top 50. \u00a77The 3D replays of your last 20 leaderboard wins are kept for 30 days, so Overglow staff can check that they're real.");
    }

    private static void send(FightRecord f) {
        sending = true;
        SharedReplays.packed(f, data -> Hub.call("/replay/board", null, Hub.args("opp", f.opponent, "start", f.start, "dur", f.durationMs, "data", data), r -> {
            sending = false;
            if (r.has("error")) Vantage.LOG.debug("a leaderboard fight wasn't kept: {}", r.get("error").getAsString());
        }), e -> { sending = false; Vantage.LOG.debug("a leaderboard fight couldn't be packed: {}", e); });
    }
}
