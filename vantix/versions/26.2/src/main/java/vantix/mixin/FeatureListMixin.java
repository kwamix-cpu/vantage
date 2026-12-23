package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.feature.FeatureRenderer;
import net.minecraft.client.renderer.feature.FeatureRendererMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/** The renderers for mobs, text, items and so on never change after the start, but were filtered out of a longer list several times a frame. */
@Mixin(FeatureRendererMap.class)
public abstract class FeatureListMixin {
    @Unique private List<FeatureRenderer<?>> vantix$all;

    @Inject(method = "put", at = @At("RETURN"))
    private void vantix$changed(CallbackInfo ci) { vantix$all = null; }

    @WrapMethod(method = "values")
    private Iterable<FeatureRenderer<?>> vantix$once(Operation<Iterable<FeatureRenderer<?>>> filter) {
        List<FeatureRenderer<?>> all = vantix$all;
        if (all == null) {
            all = new ArrayList<>();
            for (FeatureRenderer<?> r : filter.call()) all.add(r);
            vantix$all = all = List.copyOf(all);
        }
        return all;
    }
}
