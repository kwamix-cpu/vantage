package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Names are sorted without making two new objects for each comparison. */
@Mixin(NameTagFeatureRenderer.class)
public abstract class NameOrderMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/List;sort(Ljava/util/Comparator;)V"))
    private void vantix$sort(List<SubmitNodeStorage.NameTagSubmit> names, Comparator<SubmitNodeStorage.NameTagSubmit> slowly, Operation<Void> sort) {
        sort.call(names, (Comparator<SubmitNodeStorage.NameTagSubmit>) (a, b) -> Double.compare(b.distanceToCameraSq(), a.distanceToCameraSq()));
    }
}
