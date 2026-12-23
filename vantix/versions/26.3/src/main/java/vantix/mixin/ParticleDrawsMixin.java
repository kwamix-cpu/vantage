package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.client.renderer.feature.QuadParticleFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The list of what to draw for each group of particles is emptied and used again in the next frame. */
@Mixin(QuadParticleFeatureRenderer.class)
public abstract class ParticleDrawsMixin {
    @Unique private final List<IdentityHashMap<Object, Object>> vantix$maps = new ArrayList<>();
    @Unique private int vantix$used;

    @WrapOperation(method = "prepareGroup", at = @At(value = "NEW", target = "()Ljava/util/IdentityHashMap;"))
    private IdentityHashMap<?, ?> vantix$again(Operation<IdentityHashMap<?, ?>> make) {
        if (vantix$used == vantix$maps.size()) vantix$maps.add(new IdentityHashMap<>());
        return vantix$maps.get(vantix$used++);
    }

    @Inject(method = "finishExecute", at = @At("HEAD"))
    private void vantix$drawn(CallbackInfo ci) {
        // a list that once grew stays big, and emptying it takes longer than a new one
        for (int i = vantix$used; i-- > 0; ) {
            if (vantix$maps.get(i).size() > 16) vantix$maps.remove(i);
            else vantix$maps.get(i).clear();
        }
        vantix$used = 0;
    }
}
