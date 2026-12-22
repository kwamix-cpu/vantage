package vantix.base.mixin.memory;

import com.mojang.blaze3d.audio.SoundBuffer;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.memory.Sounds;

import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Lets go of the sounds that haven't been played for a while, see {@link Sounds}. */
@Mixin(SoundBufferLibrary.class)
abstract class SoundLibraryMixin {
    @Shadow @Final private Map<Identifier, CompletableFuture<SoundBuffer>> cache;

    /** When each sound was last asked for. The ones the game loads ahead aren't in here: they're kept. */
    @Unique private final Object2LongOpenHashMap<Identifier> vantix$asked = new Object2LongOpenHashMap<>();
    @Unique private long vantix$looked = System.nanoTime();

    @Inject(method = "getCompleteBuffer", at = @At("HEAD"))
    private void vantix$look(Identifier sound, CallbackInfoReturnable<CompletableFuture<SoundBuffer>> cir) {
        long now = System.nanoTime();
        if (vantix$asked.containsKey(sound) || !cache.containsKey(sound)) vantix$asked.put(sound, now);
        if (now - vantix$looked < Sounds.LOOK_EVERY) return;
        vantix$looked = now;
        Iterator<Object2LongMap.Entry<Identifier>> each = vantix$asked.object2LongEntrySet().iterator();
        while (each.hasNext()) {
            Object2LongMap.Entry<Identifier> entry = each.next();
            if (now - entry.getLongValue() < Sounds.IDLE) continue;
            CompletableFuture<SoundBuffer> loading = cache.get(entry.getKey());
            if (loading != null) {
                if (!loading.isDone()) continue;
                if (!loading.isCompletedExceptionally()) {
                    SoundBuffer buffer = loading.join();
                    if (((Sounds.Buffer) buffer).vantix$playing()) continue;
                    buffer.discardAlBuffer();
                }
                cache.remove(entry.getKey());
            }
            each.remove();
        }
    }

    @Inject(method = "preload", at = @At("RETURN"))
    private void vantix$keep(Collection<Sound> sounds, CallbackInfoReturnable<CompletableFuture<?>> cir) {
        sounds.forEach(sound -> vantix$asked.removeLong(sound.getPath()));
    }

    @Inject(method = "clear", at = @At("RETURN"))
    private void vantix$cleared(CallbackInfo ci) {
        vantix$asked.clear();
    }
}
