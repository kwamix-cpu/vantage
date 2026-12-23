package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.FarFirst;

/** See through models are sorted by numbers that are worked out once for each, instead of again for every comparison. */
@Mixin(ModelFeatureRenderer.class)
public abstract class ClearOrderMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/List;sort(Ljava/util/Comparator;)V"))
    private void vantix$sort(List<SubmitNodeStorage.TranslucentModelSubmit<?>> models, Comparator<?> slowly, Operation<Void> sort) {
        FarFirst.sort(models, m -> m.position().lengthSquared());
    }
}
