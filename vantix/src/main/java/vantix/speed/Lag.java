package vantix.speed;

/**
 * How far the world runs behind. When a tick takes longer than its 50 ms, everything timed in ticks takes longer too:
 * eating, mining, potions, the day. This says how much, so those can keep the time on the clock.
 *
 * <p>It goes by the average of the last two seconds. A single slow tick doesn't count, as the game makes up for that by
 * itself with the next ones.
 */
public final class Lag {
    private Lag() {}

    private static final int SPAN = 40;
    private static final long[] took = new long[SPAN];
    private static Object world;
    private static long sum, started;
    private static int at;
    private static double rate = 1, left, before, total;
    private static int extra;

    public static void starts() { started = System.nanoTime(); }

    /** After each tick of the world. The length is what a tick should take; not normal is frozen or sped up by command. */
    public static void ends(Object server, float length, boolean normal) {
        note(server, System.nanoTime() - started, length, normal && Switches.keepTime.getAsBoolean());
    }

    static void note(Object server, long nanos, float length, boolean on) {
        if (server != world) {
            world = server;
            java.util.Arrays.fill(took, 0);
            sum = 0;
            left = 0;
        }
        sum += nanos - took[at];
        took[at] = nanos;
        at = (at + 1) % SPAN;
        double slow = sum / (double) SPAN / 1e6 / length;
        if (!on || slow < 1.02) {
            rate = 1;
            extra = 0;
            left = 0;
            return;
        }
        rate = 1 / slow;
        left += slow - 1;
        extra = (int) left;
        left -= extra;
        before = total;
        total = (total + slow) % 1000;
        if (total < before) before = total - slow;
    }

    /** How long a tick took on average in the last two seconds, in ms. */
    public static double average() { return sum / (double) SPAN / 1e6; }

    /** How many ticks went missing before this one. */
    public static int extra() { return extra; }

    public static boolean slow() { return rate < 1; }

    /** Something that should take this many ticks, in the ticks the world gets done in that time. */
    public static int ticks(int normal) { return rate == 1 || normal <= 1 ? normal : Math.max(1, (int) Math.ceil(normal * rate - 1e-6)); }

    public static float ticks(float normal) { return (float) (normal * rate); }

    /** How far something gets in one tick, or in the ticks since it began. */
    public static float progress(float normal) { return rate == 1 ? normal : (float) (normal / rate); }

    /** Something that's done this many times a tick. */
    public static int times(int normal) { return rate == 1 ? normal : (int) (Math.floor(normal * total) - Math.floor(normal * before)); }
}
