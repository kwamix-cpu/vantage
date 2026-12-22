package vantix.speed;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.raid.Raider;

/** Mobs far from every player that nobody would miss a few steps of. */
public final class Far {
    private Far() {}

    private static final int RANGE = 48;

    /** Whether this mob sits this tick out. */
    public static boolean rests(ServerLevel level, Entity e) {
        if (!Switches.farMobs.getAsBoolean() || (level.getGameTime() + e.getId() & 3) == 0 || !(e instanceof Mob m)) return false;
        if (m.tickCount < 200 || !m.isAlive() || !m.onGround() || m.isInWater() || m.isInLava() || m.isOnFire() || m.hurtTime > 0) return false;
        if (m.isPassenger() || m.isVehicle() || m.isLeashed() || m.getTarget() != null || !m.getActiveEffects().isEmpty() || m.isOnPortalCooldown()) return false;
        if (m instanceof AgeableMob a && a.getAge() != 0 || m instanceof Raider r && r.hasActiveRaid() || m instanceof EnderDragon || m instanceof WitherBoss) return false;
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && Math.abs(p.getX() - m.getX()) <= RANGE && Math.abs(p.getZ() - m.getZ()) <= RANGE) return false;
        }
        return true;
    }
}
