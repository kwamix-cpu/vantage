package vantix.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Particles and sounds that come from another thread, such as one of a mod that moves mobs beside the game, wait for the game's own thread. */
@Mixin(value = ClientLevel.class, priority = 1100)
public abstract class SideThreadMixin {
    @Unique private void vantix$wait(CallbackInfo ci, Runnable what) {
        Minecraft mc = Minecraft.getInstance();
        ci.cancel();
        mc.execute(() -> { if (mc.level == (Object) this) what.run(); });
    }

    @Unique private static boolean vantix$beside() { return !Minecraft.getInstance().isSameThread(); }

    @Unique private ClientLevel vantix$me() { return (ClientLevel) (Object) this; }

    @Shadow private void playSound(double x, double y, double z, SoundEvent sound, SoundSource kind, float loud, float pitch, boolean late, long seed) { throw new AssertionError(); }

    @Inject(method = "playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V", at = @At("HEAD"), cancellable = true)
    private void vantix$sound0(double x, double y, double z, SoundEvent sound, SoundSource kind, float loud, float pitch, boolean late, CallbackInfo ci) { if (vantix$beside()) vantix$wait(ci, () -> vantix$me().playLocalSound(x, y, z, sound, kind, loud, pitch, late)); }

    @Inject(method = "playLocalSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V", at = @At("HEAD"), cancellable = true)
    private void vantix$sound1(Entity mob, SoundEvent sound, SoundSource kind, float loud, float pitch, CallbackInfo ci) { if (vantix$beside()) vantix$wait(ci, () -> vantix$me().playLocalSound(mob, sound, kind, loud, pitch)); }

    @Inject(method = "playPlayerSound(Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V", at = @At("HEAD"), cancellable = true)
    private void vantix$sound2(SoundEvent sound, SoundSource kind, float loud, float pitch, CallbackInfo ci) { if (vantix$beside()) vantix$wait(ci, () -> vantix$me().playPlayerSound(sound, kind, loud, pitch)); }

    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V", at = @At("HEAD"), cancellable = true)
    private void vantix$sound3(Entity except, Entity mob, Holder<SoundEvent> sound, SoundSource kind, float loud, float pitch, long seed, CallbackInfo ci) { if (vantix$beside()) vantix$wait(ci, () -> vantix$me().playSeededSound(except, mob, sound, kind, loud, pitch, seed)); }

    @Inject(method = "playSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZJ)V", at = @At("HEAD"), cancellable = true)
    private void vantix$sound4(double x, double y, double z, SoundEvent sound, SoundSource kind, float loud, float pitch, boolean late, long seed, CallbackInfo ci) { if (vantix$beside()) vantix$wait(ci, () -> playSound(x, y, z, sound, kind, loud, pitch, late, seed)); }

    @Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V", at = @At("HEAD"), cancellable = true)
    private void vantix$particle5(ParticleOptions kind, double x, double y, double z, double dx, double dy, double dz, CallbackInfo ci) { if (vantix$beside()) vantix$wait(ci, () -> vantix$me().addParticle(kind, x, y, z, dx, dy, dz)); }

    @Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;ZZDDDDDD)V", at = @At("HEAD"), cancellable = true)
    private void vantix$particle6(ParticleOptions kind, boolean always, boolean seen, double x, double y, double z, double dx, double dy, double dz, CallbackInfo ci) { if (vantix$beside()) vantix$wait(ci, () -> vantix$me().addParticle(kind, always, seen, x, y, z, dx, dy, dz)); }

    @Inject(method = "addAlwaysVisibleParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V", at = @At("HEAD"), cancellable = true)
    private void vantix$particle7(ParticleOptions kind, double x, double y, double z, double dx, double dy, double dz, CallbackInfo ci) { if (vantix$beside()) vantix$wait(ci, () -> vantix$me().addAlwaysVisibleParticle(kind, x, y, z, dx, dy, dz)); }

    @Inject(method = "addAlwaysVisibleParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V", at = @At("HEAD"), cancellable = true)
    private void vantix$particle8(ParticleOptions kind, boolean always, double x, double y, double z, double dx, double dy, double dz, CallbackInfo ci) { if (vantix$beside()) vantix$wait(ci, () -> vantix$me().addAlwaysVisibleParticle(kind, always, x, y, z, dx, dy, dz)); }
}
