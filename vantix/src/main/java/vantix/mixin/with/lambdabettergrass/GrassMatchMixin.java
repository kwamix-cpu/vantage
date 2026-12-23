package vantix.mixin.with.lambdabettergrass;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;
import java.util.function.Predicate;

/** LambdaBetterGrass sets up a whole search for each block next to each plant, for a list that has one or two things in it. */
@Pseudo
@Mixin(targets = "dev.lambdaurora.lambdabettergrass.metadata.layer.LBGLayerTypeData", remap = false)
public abstract class GrassMatchMixin {
    @Shadow @Final private List<? extends Predicate<BlockState>> matchers;

    @WrapMethod(method = "match", require = 0, remap = false)
    private boolean vantix$plain(BlockState state, Operation<Boolean> game) {
        if (matchers.isEmpty()) return game.call(state);
        for (int i = 0, n = matchers.size(); i < n; i++) if (matchers.get(i).test(state)) return true;
        return false;
    }
}
