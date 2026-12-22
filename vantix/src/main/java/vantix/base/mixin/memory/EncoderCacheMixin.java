package vantix.base.mixin.memory;

import com.google.common.cache.LoadingCache;
import net.minecraft.util.EncoderCache;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.memory.Leaving;

/** Items that were written once are remembered along with all registries of the world they're from; forgets them with it. */
@Mixin(EncoderCache.class)
abstract class EncoderCacheMixin implements Leaving.World {
    @Shadow @Final private LoadingCache<?, ?> cache;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$made(int size, CallbackInfo ci) {
        Leaving.remember(this);
    }

    @Override
    public void vantix$letGo() {
        cache.invalidateAll();
    }
}
