package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.SimpleUnbakedGeometry;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.look.PaneEnds;

/** See {@link PaneEnds}. */
@Mixin(SimpleUnbakedGeometry.class)
public abstract class PaneEndsMixin {
    @ModifyExpressionValue(method = "bake(Ljava/util/List;Lnet/minecraft/client/renderer/block/model/TextureSlots;Lnet/minecraft/client/resources/model/ModelBaker;Lnet/minecraft/client/resources/model/ModelState;Lnet/minecraft/client/resources/model/ModelDebugName;)Lnet/minecraft/client/resources/model/QuadCollection;", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/model/BlockElementFace;cullForDirection()Lnet/minecraft/core/Direction;"))
    private static Direction vantix$hidden(Direction by, @Local BlockElement box, @Local Direction side) {
        return by != null || box.rotation() != null ? by : PaneEnds.hiddenBy(box.from(), box.to(), side);
    }
}
