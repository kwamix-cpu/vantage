package vantix.speed.mixin.rest;

import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Bed;
import vantix.speed.Rests;

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$RebindableTickingBlockEntityWrapper")
abstract class BedMixin implements Bed {
    @Shadow private TickingBlockEntity ticker;
    @Unique private boolean vantix$out;
    @Unique private long vantix$last;
    @Unique private @Nullable Rests vantix$who;

    @Override
    public boolean vantix$asleep(long now) {
        if (!vantix$out) return false;
        vantix$last = now;
        return true;
    }

    @Override
    public void vantix$wake() {
        if (!vantix$out) return;
        vantix$out = false;
        if (vantix$who != null && vantix$last != 0) vantix$who.vantix$woke(vantix$last);
        vantix$last = 0;
    }

    @Inject(method = "rebind", at = @At("HEAD"))
    private void vantix$other(CallbackInfo ci) {
        if (vantix$who != null) vantix$who.vantix$wake();
        vantix$out = false;
        vantix$who = null;
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void vantix$done(CallbackInfo ci) {
        Rests w = vantix$who;
        if (w == null) {
            if (!(ticker instanceof Rests.Entry e) || !(e.vantix$entity() instanceof Rests r)) return;
            vantix$who = w = r;
        }
        if (!w.vantix$tired()) return;
        vantix$out = true;
        w.vantix$lie(this);
    }
}
