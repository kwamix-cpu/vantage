package vantage.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

/**
 * How fast you hit someone once they come into range (1.3.17), for the hit indicator.
 *
 * The time starts when the nearest part of their hitbox is as close to your eyes as you can reach, with nothing solid in between.
 * Where your crosshair is doesn't matter. Positions change once a tick and the game draws the way from one to the next during the tick
 * after it, so the moment is worked out on that way: it's when you see them come into range, not up to 50 ms off.
 *
 * Only your first hit after that has a time. Someone who stays in range has to leave it before the next one is timed.
 */
public final class RangeTime {
    private RangeTime() {}

    /** No time: they were in range already, or too long for it to say how fast you were. */
    public static final int NONE = -1;
    private static final int MOST_MS = 2000;
    private static final long TICK = 50_000_000L;

    /** How far they are past your reach (below 0: in range), since when they've been in it, and whether you've hit them since. */
    private static final class Seen { double past; boolean in, hit; long since, tick; }

    private static final Map<Integer, Seen> SEEN = new HashMap<>();
    private static Object world;
    private static long ticks;

    /** Once a tick, after everyone has moved. */
    public static void tick(Minecraft mc) {
        Player me = mc.player;
        if (me == null || mc.level == null || !me.isAlive() || !vantage.hud.Hud.HIT.timed()) {
            SEEN.clear();
            return;
        }
        if (world != mc.level) { SEEN.clear(); world = mc.level; }
        long now = System.nanoTime();
        double reach = me.entityInteractionRange();
        ticks++;
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, me.getBoundingBox().inflate(reach + 5), x -> x != me && x.isAlive())) {
            double past = Math.sqrt(e.getBoundingBox().distanceToSqr(me.getEyePosition())) - reach;
            see(e.getId(), past, past > 0 || me.hasLineOfSight(e), now);
        }
        SEEN.values().removeIf(s -> s.tick != ticks);
    }

    /** Where one of them is now. clear: nothing solid is in between. */
    static void see(int id, double past, boolean clear, long now) {
        Seen s = SEEN.get(id);
        boolean first = s == null, in = past <= 0 && clear;
        if (first) SEEN.put(id, s = new Seen());
        if (in && !s.in) {
            double part = first || s.past <= 0 ? 0 : s.past / (s.past - past);
            s.since = now + (long) (part * TICK);
            s.hit = false;
        }
        s.in = in;
        s.past = past;
        s.tick = ticks;
    }

    /** You're hitting them now: the ms since they came into range, or {@link #NONE}. */
    static int hit(int id, long now) {
        Seen s = SEEN.get(id);
        if (s == null || !s.in || s.hit) return NONE;
        s.hit = true;
        long ms = Math.max(0, Math.round((now - s.since) / 1e6));
        return ms > MOST_MS ? NONE : (int) ms;
    }

    static void clear() { SEEN.clear(); }
}
