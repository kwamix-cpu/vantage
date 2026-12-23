package vantix.mixin.world;

import net.minecraft.world.level.levelgen.densityfunction.DensityBufferPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.Notes;

import java.lang.ref.SoftReference;

/** C2ME has a place for each thread instead, that Java may take away at any moment. It stays while there's memory. */
@Pseudo
@Mixin(targets = "com.ishland.c2me.opts.allocs.common.ObjectCachingUtils", remap = false)
public abstract class C2meNotesMixin {
    @Unique private static final ThreadLocal<SoftReference<DensityBufferPool>> vantix$own = new ThreadLocal<>();

    @Inject(method = "returnCachedSampleBufferPool", at = @At("HEAD"), require = 0, remap = false)
    private static void vantix$back(DensityBufferPool place, CallbackInfo ci) {
        ((Notes) place).vantix$back();
        place.garbageCollect();
        var own = vantix$own.get();
        if (own == null || own.get() != place) vantix$own.set(new SoftReference<>(place));
    }
}
