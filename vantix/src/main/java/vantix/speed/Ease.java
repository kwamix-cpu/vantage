package vantix.speed;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;

/** Has the world do less, step by step, while its ticks take too long, and more again once there's time for it. */
public final class Ease {
    private Ease() {}

    private static final int STEPS = 4, EVERY = 100;
    private static int step, ticks, wanted, set;
    private static Object world;

    public static void tick(MinecraftServer server) {
        if (server != world) {
            world = server;
            step = ticks = wanted = set = 0;
        }
        if (++ticks < EVERY) return;
        ticks = 0;
        boolean on = Switches.easeOff.getAsBoolean();
        if (!on && step == 0) return;
        double took = Lag.average();
        int next = !on ? 0 : took > 42 ? Math.min(STEPS, step + 1) : took < 25 ? Math.max(0, step - 1) : step;
        PlayerList all = server.getPlayerList();
        int now = all.getSimulationDistance();
        // changed in the options since
        boolean changed = step == 0 || now != set;
        if (next == step && !changed) return;
        if (changed) wanted = now;
        step = next;
        set = Math.max(Math.min(wanted, 4), wanted - 2 * step);
        if (set != now) all.setSimulationDistance(set);
    }

    /** The most mobs of a kind there may be. */
    public static int mobs(int normal) { return step == 0 ? normal : Math.max(1, normal * (10 - 2 * step) / 10); }
}
