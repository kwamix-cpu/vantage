package vantage.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import vantage.config.Prefs;
import vantage.tweaks.InstantSounds;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Your hits show the moment you hit (1.3.17), not a ping later: the red flash, the hurt sound and the sound of your swing. When the
 * server's own copy of those arrives it's skipped, so nothing shows twice.
 *
 * It's only how the hit looks and sounds. Nothing is sent, and damage, knockback, health and Vantage's own numbers still wait for the server.
 * A hit is shown early only when the server should take it: they aren't in their hit cooldown or blocking, you can hurt them, and the server has
 * confirmed hits before. When it turns down two in a row (a safe zone, say), hits wait for the server again until one counts.
 */
public final class InstantHits {
    private InstantHits() {}

    /** The hit cooldown on the server, and a little more: the next hit isn't shown early while that's in doubt. */
    private static final long COOLDOWN_NS = 525_000_000L;
    /** The server's answer to a hit shown early can take this long. */
    private static final long ANSWER_NS = 2_000_000_000L;
    private static final int MOST_WRONG = 2;

    /** A hit shown early: which of your hits it was, and when. */
    private record Early(int hit, long at) {}

    /** The one on each player (by id) that the server hasn't answered yet. */
    private static final Map<Integer, Early> SHOWN = new HashMap<>();
    /** The last hit shown early on each player. */
    private static final Map<Integer, Long> LAST = new HashMap<>();
    /** The sounds the game picked for the attack that's going on, which only the server would play. */
    private static final List<SoundEvent> SOUNDS = new ArrayList<>();
    private static int wrong;
    /** The number of the hit that's going on. */
    private static int current;
    private static boolean showing;
    private static Object connection;

    /** An attack is starting. */
    static void begin() {
        SOUNDS.clear();
        current++;
    }

    /** The number of the hit that's going on, to say later what became of it. */
    static int current() { return current; }

    /** The game's own attack code asks for a sound that it leaves to the server. */
    public static void sound(SoundEvent s) { if (SOUNDS.size() < 8) SOUNDS.add(s); }

    /** You hit this player, and the attack has gone out. */
    static void hit(Player self, Player target) {
        long now = System.nanoTime();
        var conn = Minecraft.getInstance().getConnection();
        if (conn != connection) {
            connection = conn;
            forget();
        }
        if (!Prefs.HitReg.INSTANT.on() || target.isBlocking() || target.isInvulnerable() || !self.canHarmPlayer(target) || !vulnerable(target)
                || !HitReg.counts(target, now) || !early(target.getId(), now)) return;
        showing = true;
        try {
            target.handleDamageEvent(self.damageSources().playerAttack(self));
        } finally {
            showing = false;
        }
        if (Prefs.HitReg.INSTANT_SOUNDS.on()) for (SoundEvent s : SOUNDS) InstantSounds.once(s, self.getSoundSource(), self.getX(), self.getY(), self.getZ());
    }

    private static boolean vulnerable(Player p) {
        var conn = Minecraft.getInstance().getConnection();
        var info = conn == null ? null : conn.getPlayerInfo(p.getUUID());
        return info != null && info.getGameMode().isSurvival();
    }

    /** Whether to show a hit on them now, which it then counts as shown. */
    static boolean early(int id, long now) {
        if (wrong >= MOST_WRONG) return false;
        Long last = LAST.get(id);
        if (last != null && now - last < COOLDOWN_NS) return false;
        Early open = SHOWN.get(id);
        if (open != null && now - open.at < ANSWER_NS) return false;   // on a very high ping, one at a time
        if (LAST.size() > 200) LAST.values().removeIf(t -> now - t > ANSWER_NS);
        LAST.put(id, now);
        SHOWN.put(id, new Early(current, now));
        return true;
    }

    /** The game is showing a hit early right now, so it isn't the server's word. */
    public static boolean showing() { return showing; }

    /** The server says this one was hurt. True when that hit was already shown, once for each. */
    public static boolean shown(Entity target, DamageSource by) {
        if (showing || SHOWN.isEmpty()) return false;
        return by != null && by.getEntity() == Minecraft.getInstance().player && by.getDirectEntity() == by.getEntity() && answered(target.getId(), System.nanoTime());
    }

    static boolean answered(int id, long now) {
        Early e = SHOWN.remove(id);
        return e != null && now - e.at < ANSWER_NS;
    }

    /** What became of your hit with this number on this player: see {@link HitReg}. */
    static void result(int id, int hit, int result) {
        if (result == HitReg.REG_OK) {
            wrong = 0;
            return;
        }
        Early e = SHOWN.get(id);
        if (e == null || e.hit != hit) return;
        SHOWN.remove(id);
        if (result == HitReg.REG_GHOST) wrong++;
    }

    static void forget() {
        SHOWN.clear();
        LAST.clear();
        wrong = 0;
    }
}
