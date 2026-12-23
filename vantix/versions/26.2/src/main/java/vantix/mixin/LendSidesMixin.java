package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.LentSides;

/** The game copies all sides of an item's model for every item in every frame. See {@link LentSides}. */
@Mixin(CuboidItemModelWrapper.class)
public abstract class LendSidesMixin {
    @WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Ljava/util/List;addAll(Ljava/util/Collection;)Z"))
    private boolean vantix$lend(List<Object> to, Collection<Object> sides, Operation<Boolean> copy, @Local ItemStackRenderState.LayerRenderState layer) {
        if (!(sides instanceof List<Object> list) || !to.isEmpty() || to != (Object) layer.prepareQuadList()) return copy.call(to, sides);
        ((LentSides) layer).vantix$lend(list);
        return !list.isEmpty();
    }
}
