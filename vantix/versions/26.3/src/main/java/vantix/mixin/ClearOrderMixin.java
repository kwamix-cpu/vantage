package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.floats.FloatList;
import net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.FarFirst;

/** See through things at the same distance could swap places from one frame to the next, and flicker. They keep their order here, and sort faster. */
@Mixin(TranslucentFeatureRenderPhase.class)
public abstract class ClearOrderMixin {
    @Shadow @Final private FloatList distances;

    @WrapMethod(method = "sortIndices")
    private int[] vantix$sort(Operation<int[]> slowly) { return FarFirst.order(distances.size(), distances::getFloat); }
}
