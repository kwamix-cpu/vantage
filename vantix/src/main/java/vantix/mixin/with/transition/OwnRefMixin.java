package vantix.mixin.with.transition;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.perf.OwnRef;

import java.lang.ref.WeakReference;

@Mixin(Entity.class)
public abstract class OwnRefMixin implements OwnRef {
    @Unique private WeakReference<Object> vantix$ref;

    @Override public WeakReference<Object> vantix$ref() {
        if (vantix$ref == null) vantix$ref = new WeakReference<>(this);
        return vantix$ref;
    }
}
