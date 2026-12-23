package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.still.Shaders;

/** The game walks every list of a step of the frame to see that nothing is drawn in it. Here the step remembers if anything came in. */
@Mixin(SimpleFeatureRenderPhase.class)
public abstract class PhaseMixin {
    @Unique private boolean vantix$any;

    @Inject(method = "submit", at = @At("HEAD"))
    private void vantix$came(CallbackInfo ci) { vantix$any = true; }

    @Inject(method = "clear", at = @At("TAIL"))
    private void vantix$gone(CallbackInfo ci) { vantix$any = false; }

    @WrapMethod(method = "isEmpty")
    private boolean vantix$empty(Operation<Boolean> walk) { return !vantix$any || walk.call(); }

    /** Solid kinds first, with those drawn by the same shader next to each other. */
    @Unique private static final Comparator<Map.Entry<Object, Collection<?>>> vantix$ORDER = Comparator.comparingInt(e -> {
        if (!(e.getKey() instanceof RenderType type)) return Integer.MAX_VALUE;
        return type.hasBlending() ? Integer.MAX_VALUE : System.identityHashCode(type.pipeline());
    });

    /** The game draws the kinds in whatever order its map has them, so the graphics card changes shaders back and forth. */
    @SuppressWarnings("unchecked")
    @WrapOperation(method = "sortFeatureInto", at = @At(value = "INVOKE", target = "Ljava/util/Map;values()Ljava/util/Collection;"))
    private static Collection<Object> vantix$together(Map<Object, Object> kinds, Operation<Collection<Object>> values) {
        if (kinds.size() < 2 || Shaders.there()) return values.call(kinds);
        List<Map.Entry<Object, Collection<?>>> order = new ArrayList<>((Collection<Map.Entry<Object, Collection<?>>>) (Object) kinds.entrySet());
        order.sort(vantix$ORDER);
        List<Object> to = new ArrayList<>(order.size());
        for (var e : order) if (!e.getValue().isEmpty()) to.add(e.getValue());
        return to;
    }
}
