package vantix.perf;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

import java.util.function.BooleanSupplier;

/**
 * What Vantix asks Vantage when both are installed: whether you're in a fight, and whether you're watching a replay.
 * Without Vantage, a fight is the few seconds after you hit a player or one hurts you.
 */
public final class Link {
    private static final long FIGHT_MS = 8000;

    private static long lastHit;

    private Link() {}

    public static void init() {
        AttackEntityCallback.EVENT.register((player, level, hand, target, result) -> {
            if (level.isClientSide() && target instanceof Player) lastHit = System.currentTimeMillis();
            return InteractionResult.PASS;
        });
    }

    /** Once a tick: hurt with another player in reach. */
    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.player.hurtTime <= 0 || mc.player.hurtTime < mc.player.hurtDuration - 1) return;
        for (Player p : mc.level.players())
            if (p != mc.player && !p.isSpectator() && p.distanceToSqr(mc.player) < 36) { lastHit = System.currentTimeMillis(); return; }
    }

    public static boolean fighting() {
        Boolean vantage = ask("vantage:fighting");
        return vantage != null ? vantage : System.currentTimeMillis() - lastHit < FIGHT_MS;
    }

    /** A replay or a recorded session is playing. */
    public static boolean watching() { return Boolean.TRUE.equals(ask("vantage:watching")); }

    private static Boolean ask(String key) {
        return FabricLoader.getInstance().getObjectShare().get(key) instanceof BooleanSupplier s ? s.getAsBoolean() : null;
    }
}
