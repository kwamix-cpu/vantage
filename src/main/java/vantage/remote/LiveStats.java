package vantage.remote;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import vantage.combat.FightTracker;

/**
 * What a player shares while they allow a staff member's live view (see {@link Hub}): their health, armour, held
 * item, FPS, ping, CPS and current fight. No position, server, chat or screen.
 */
final class LiveStats {
    private LiveStats() {}

    static JsonObject snapshot(Minecraft mc) {
        JsonObject o = new JsonObject();
        var p = mc.player;
        if (p == null) return o;
        o.addProperty("hp", Math.round(p.getHealth() * 10) / 10.0);
        o.addProperty("maxhp", Math.round(p.getMaxHealth()));
        o.addProperty("food", p.getFoodData().getFoodLevel());
        o.addProperty("armor", p.getArmorValue());
        o.addProperty("held", p.getMainHandItem().isEmpty() ? "nothing" : p.getMainHandItem().getHoverName().getString());
        o.addProperty("fps", mc.getFps());
        try {
            var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(p.getUUID());
            if (info != null) o.addProperty("ping", info.getLatency());
        } catch (Throwable ignored) {
        }
        o.addProperty("cps", vantage.hud.HudEvents.cps());
        if (FightTracker.active()) {
            o.addProperty("opp", FightTracker.opponent.name);
            o.addProperty("hits", FightTracker.hits);
            o.addProperty("swings", FightTracker.swings);
            o.addProperty("combo", FightTracker.combo);
            o.addProperty("taken", FightTracker.taken);
            o.addProperty("reach", FightTracker.hits > 0 ? Math.round(FightTracker.reachSum / FightTracker.hits * 100) / 100.0 : 0);
        }
        return o;
    }
}
