package vantage.remote;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import vantage.config.BoolOption;

import java.util.HashSet;
import java.util.Set;

/**
 * What the Vantage team's locks take away from a player's client (1.3.14-beta.3): a mod that's locked off is gone from
 * the HUD page, the HUD editor, search and the screen, and a locked side menu page can't be opened any way. The
 * player's own settings are kept and come back with the unlock. Staff keep seeing both, marked LOCKED.
 *
 * Besides setting ids, "locks" in client.json can name a side menu page ("page:Coach") or a card on the HUD page
 * without a switch of its own ("mod:Nametags"). Older versions ignore those names.
 */
public final class Locks {
    private Locks() {}

    public static final String PAGE = "page:", MOD = "mod:";

    /** Names that are gone for this client, and names that are locked off for players at all (for the staff mark). */
    private static Set<String> gone = Set.of(), marked = Set.of();
    private static int revision;

    /** Goes up when a page or mod appears or disappears, so an open menu builds itself again. */
    public static int revision() { return revision; }

    /** The live file changed, an end time passed or your role changed. Game thread. */
    static void use(JsonObject locks) {
        Set<String> g = new HashSet<>(), m = new HashSet<>();
        for (var e : locks.entrySet()) {
            Remote.Lock l;
            try {
                l = Remote.Lock.parse(e.getValue());
            } catch (RuntimeException bad) {
                continue;
            }
            if (l == null || l.soft() || !off(l.value())) continue;
            if (l.applies()) g.add(e.getKey());
            if (l.live()) m.add(e.getKey());
        }
        if (g.equals(gone) && m.equals(marked)) return;
        gone = g;
        marked = m;
        revision++;
    }

    private static boolean off(JsonElement v) { return v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isBoolean() && !v.getAsBoolean(); }

    /** This switch is locked off for you: its mod is gone from your client. */
    public static boolean gone(BoolOption o) { return o != null && gone.contains(o.id); }

    /** This page or mod name ("page:Coach", "mod:Nametags") is locked for you. */
    public static boolean gone(String name) { return gone.contains(name); }

    public static boolean pageGone(String title) { return gone(PAGE + title); }

    /** Locked off for players, while you still see it: staff get a LOCKED mark. */
    public static boolean marked(String name) { return marked.contains(name) && !gone.contains(name); }
}
