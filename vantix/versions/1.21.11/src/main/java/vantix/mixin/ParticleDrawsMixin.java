package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.HashMap;
import net.minecraft.client.renderer.state.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The list of what to draw for each group of particles is emptied and used again in the next frame. */
@Mixin(QuadParticleRenderState.class)
public abstract class ParticleDrawsMixin {
    @Unique private HashMap<Object, Object> vantix$map;

    @WrapOperation(method = "prepare", at = @At(value = "NEW", target = "()Ljava/util/HashMap;"))
    private HashMap<?, ?> vantix$again(Operation<HashMap<?, ?>> make) {
        // a list that once grew stays big, and emptying it takes longer than a new one
        if (vantix$map == null || vantix$map.size() > 12) return vantix$map = new HashMap<>();
        vantix$map.clear();
        return vantix$map;
    }
}
