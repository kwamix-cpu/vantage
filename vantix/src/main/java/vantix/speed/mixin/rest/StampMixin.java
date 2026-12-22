package vantix.speed.mixin.rest;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Bed;
import vantix.speed.Idle;
import vantix.speed.Rests;

import java.util.ArrayList;
import java.util.List;

@Mixin(BlockEntity.class)
abstract class StampMixin implements Rests {
    @Unique private int vantix$stamp;
    @Unique private boolean vantix$tired;
    @Unique private @Nullable Bed vantix$bed;
    @Unique private @Nullable List<Idle> vantix$watchers;

    @Override public int vantix$stamp() { return vantix$stamp; }

    @Override
    public void vantix$touch() {
        vantix$stamp++;
        vantix$wake();
        if (vantix$watchers != null) Idle.wake(vantix$watchers);
    }

    @Override
    public void vantix$wake() {
        vantix$tired = false;
        Bed b = vantix$bed;
        if (b == null) return;
        vantix$bed = null;
        b.vantix$wake();
    }

    @Override public void vantix$rest() { vantix$tired = true; }

    @Override
    public boolean vantix$tired() {
        boolean t = vantix$tired;
        if (t) vantix$tired = false;
        return t;
    }

    @Override public void vantix$lie(Bed bed) { vantix$bed = bed; }

    @Override
    public void vantix$watch(Idle who) {
        if (vantix$watchers == null) vantix$watchers = new ArrayList<>(2);
        vantix$watchers.add(who);
    }

    @Override
    public void vantix$unwatch(Idle who) {
        if (vantix$watchers == null) return;
        vantix$watchers.remove(who);
        if (vantix$watchers.isEmpty()) vantix$watchers = null;
    }

    @Inject(method = {"setChanged()V", "setRemoved", "clearRemoved", "setBlockState"}, at = @At("RETURN"))
    private void vantix$changed(CallbackInfo ci) { vantix$touch(); }
}
