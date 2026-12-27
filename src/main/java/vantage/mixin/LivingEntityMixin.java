package vantage.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.combat.JumpResets;

/**
 * Exact moments for the jump reset tracker, for your own player only:
 * - jumpFromGround: a real jump. Knockback also lifts you off the ground, so a jump can't be read
 *   from movement without counting every grounded hit as a jump.
 * - handleDamageEvent: the moment the server's "you were hurt" packet is handled, with who hit you,
 *   so the hit is timed below one tick and fall, fire and poison damage can be told apart.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "jumpFromGround()V", at = @At("HEAD"))
    private void vantage$onJump(CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player) {
            try {
                JumpResets.onJump(System.nanoTime());
            } catch (Throwable t) {
                vantage.Vantage.LOG.debug("jump hook failed", t);
            }
        }
    }

    // 1.3.13: the server's death event (entity event 3) for a player, so a kill counts even where their health is hidden.
    // require = 0: without it, deaths are still read from health, respawns and chat
    @Inject(method = "handleEntityEvent(B)V", at = @At("HEAD"), require = 0)
    private void vantage$onEntityEvent(byte id, CallbackInfo ci) {
        if (id != 3 || !((Object) this instanceof net.minecraft.world.entity.player.Player)) return;
        try {
            vantage.combat.FightTracker.onDeathEvent((net.minecraft.world.entity.Entity) (Object) this);
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("death hook failed", t);
        }
    }

    // require = 0: if this ever stops matching, hits are still found from the hurt animation (tick timing)
    @Inject(method = "handleDamageEvent(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$onDamage(DamageSource source, CallbackInfo ci) {
        try {
            // a hit of yours that was already shown the moment you hit (InstantHits) doesn't show again, but the rest here still hears of it
            if (vantage.combat.InstantHits.shown((LivingEntity) (Object) this, source)) ci.cancel();
            else vantage.tweaks.DamageTint.hurt((LivingEntity) (Object) this, source);
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("tint hook failed", t);
        }
        if (vantage.combat.InstantHits.showing() || !((Object) this instanceof net.minecraft.world.entity.player.Player victim)) return;
        net.minecraft.world.entity.Entity by = null;
        String type = null;
        try {
            by = source == null ? null : source.getEntity();
            type = source == null ? null : source.typeHolder().getRegisteredName();
        } catch (Throwable ignored) {
        }
        if (by == (Object) this) { by = null; type = null; }   // your own crystal is nobody's hit
        if (victim != Minecraft.getInstance().player) {
            // who hurt your opponent last decides whose kill it is (1.3.14-beta.3)
            try {
                vantage.combat.FightTracker.onDamage(victim, by, type);
            } catch (Throwable t) {
                vantage.Vantage.LOG.debug("damage hook failed", t);
            }
            return;
        }
        // only hits from real players count as jump reset chances and as hits taken in a fight; mobs, fall,
        // fire and poison don't
        try {
            JumpResets.onDamage(System.nanoTime(), vantage.combat.FightTracker.isRealPlayer(by));
            vantage.combat.FightTracker.onDamage(victim, by, type);
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("damage hook failed", t);
        }
    }
}
