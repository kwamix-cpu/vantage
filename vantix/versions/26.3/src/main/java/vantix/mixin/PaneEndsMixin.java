package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
import net.minecraft.client.resources.model.cuboid.UnbakedCuboidGeometry;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.look.PaneEnds;

/** See {@link PaneEnds}. */
@Mixin(UnbakedCuboidGeometry.class)
public abstract class PaneEndsMixin {
    @ModifyExpressionValue(method = "bake*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/cuboid/CuboidFace;cullForDirection()Lnet/minecraft/core/Direction;"))
    private static Direction vantix$hidden(Direction by, @Local CuboidModelElement box, @Local Direction side) {
        return by != null || box.rotation() != null ? by : PaneEnds.hiddenBy(box.from(), box.to(), side);
    }
}
