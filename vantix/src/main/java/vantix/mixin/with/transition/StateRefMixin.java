package vantix.mixin.with.transition;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vantix.perf.OwnRef;

import java.lang.ref.WeakReference;

@Mixin(value = EntityRenderState.class, priority = 1200)
public abstract class StateRefMixin {
    @Dynamic("TRansition adds it")
    @Redirect(method = "setTransitionEntity", at = @At(value = "NEW", target = "(Ljava/lang/Object;)Ljava/lang/ref/WeakReference;", remap = false), require = 0, remap = false)
    private WeakReference<?> vantix$own(Object entity) { return OwnRef.of(entity); }
}
