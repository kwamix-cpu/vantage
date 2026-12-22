package vantix.base.mixin.memory;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.SoundBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.memory.Sounds;

/** Tells a sound which channels play it. */
@Mixin(Channel.class)
abstract class SoundChannelMixin {
    @Unique private Sounds.Buffer vantix$sound;

    @Inject(method = "attachStaticBuffer", at = @At("HEAD"))
    private void vantix$attach(SoundBuffer buffer, CallbackInfo ci) {
        vantix$let();
        vantix$sound = (Sounds.Buffer) buffer;
        vantix$sound.vantix$attach(1);
    }

    @Inject(method = "destroy", at = @At("RETURN"))
    private void vantix$destroyed(CallbackInfo ci) {
        vantix$let();
    }

    @Unique
    private void vantix$let() {
        if (vantix$sound != null) vantix$sound.vantix$attach(-1);
        vantix$sound = null;
    }
}
