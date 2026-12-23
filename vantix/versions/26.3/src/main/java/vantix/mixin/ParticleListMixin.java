package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Particles come in with a few kinds of picture sheet between them. The game looks the list of each kind up for every particle; here the last ones are remembered. */
@Mixin(QuadParticleRenderState.class)
public abstract class ParticleListMixin {
    @Unique private Object vantix$kind, vantix$list, vantix$kind2, vantix$list2;

    @WrapOperation(method = "add", at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
    private Object vantix$find(Map<Object, Object> lists, Object kind, Function<Object, Object> make, Operation<Object> look) {
        if (kind == vantix$kind) return vantix$list;
        Object list = kind == vantix$kind2 ? vantix$list2 : look.call(lists, kind, make);
        vantix$kind2 = vantix$kind;
        vantix$list2 = vantix$list;
        vantix$kind = kind;
        vantix$list = list;
        return list;
    }
}
