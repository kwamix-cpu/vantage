package vantage.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.combat.InstantHits;

/** Which sounds your attack makes: the game works that out on your side too, but leaves playing them to the server. */
@Mixin(Player.class)
public abstract class AttackSoundMixin {
    // require = 0: without it, swing sounds only come from the server, like before
    @Inject(method = "playServerSideSound", at = @At("HEAD"), require = 0)
    private void vantage$attackSound(SoundEvent sound, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player) InstantHits.sound(sound);
    }
}
