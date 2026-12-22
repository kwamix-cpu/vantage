package vantix.base.mixin.memory;

import com.mojang.blaze3d.audio.SoundBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.memory.Sounds;

import java.util.concurrent.atomic.AtomicInteger;

/** Counts the channels a sound is playing on. */
@Mixin(SoundBuffer.class)
abstract class SoundBufferMixin implements Sounds.Buffer {
    @Unique private final AtomicInteger vantix$channels = new AtomicInteger();

    @Override
    public void vantix$attach(int channels) {
        vantix$channels.addAndGet(channels);
    }

    @Override
    public boolean vantix$playing() {
        return vantix$channels.get() > 0;
    }
}
